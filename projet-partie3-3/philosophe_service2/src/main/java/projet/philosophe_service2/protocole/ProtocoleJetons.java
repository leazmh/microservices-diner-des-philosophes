package projet.philosophe_service2.protocole;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.locks.Condition;
import java.util.concurrent.locks.ReentrantLock;

import projet.philosophe_service2.philosophestate.PhilosopherState;

/**
 * Partie 3.3 : protocole distribué par jetons, SANS superviseur.
 *
 * - Règle d'attribution : Pi utilise Fi et F((i mod N) + 1). Chacun peut la calculer seul.
 * - Au départ, Pi détient le jeton de sa fourchette Fi.
 * - Quand Pi a faim, il diffuse une demande horodatée (horloge de Lamport) à tous les autres.
 *   Chaque philosophe mémorise les demandes reçues.
 * - RÈGLE DES JETONS : un philosophe qui détient un jeton et qui NE MANGE PAS le donne à la demande
 *   la plus ancienne (horodatage, puis id) parmi celles qui ont besoin de cette fourchette,
 *   y compris la sienne. S'il est lui-même la plus ancienne demande, il garde le jeton.
 * - Un philosophe mange quand il détient ses deux jetons.
 *
 * Toutes les méthodes publiques peuvent être appelées en même temps (threads HTTP de Tomcat
 * + thread du cycle du philosophe) : l'état est protégé par un verrou local (ReentrantLock).
 * Les envois partent en arrière-plan (Expediteur), jamais en tenant le verrou en attente du réseau.
 */
public class ProtocoleJetons {

	private final int id;
	private final int nbPhilosophes;
	private final Transport transport;
	private final Expediteur expediteur;
	private final Observateur observateur;
	private final String prefixe;
	private final boolean traces;

	private final ReentrantLock verrou = new ReentrantLock();
	private final Condition changement = verrou.newCondition();

	// ----- état local (protégé par verrou) -----
	private long horloge = 0;                                   // horloge de Lamport
	private PhilosopherState etat = PhilosopherState.THINKING;
	private Demande maDemande = null;                           // ma demande en cours (null si je pense)
	private long monDernierFini = -1;                           // horodatage de ma dernière demande terminée
	private final Map<Integer, Demande> demandesRecues = new HashMap<>();   // une demande max par philosophe
	private final Map<Integer, Long> dernierFini = new HashMap<>();         // pour ignorer une demande déjà terminée
	private final Map<Integer, Long> jetonsDetenus = new TreeMap<>();       // fourchette -> version du jeton
	private final Map<Integer, Long> versionVue = new HashMap<>();          // fourchette -> plus grande version vue

	// ----- statistiques -----
	private long debutAttenteNs;
	private int nbRepas = 0;
	private long attenteMaxMs = 0;
	private long attenteTotaleMs = 0;
	private int jetonsEnvoyes = 0;
	private int doublonsIgnores = 0;

	public ProtocoleJetons(int id, int nbPhilosophes, Transport transport, Expediteur expediteur,
			Observateur observateur, boolean traces) {
		if (nbPhilosophes < 2 || id < 1 || id > nbPhilosophes) {
			throw new IllegalArgumentException("id " + id + " invalide pour " + nbPhilosophes + " philosophes");
		}
		this.id = id;
		this.nbPhilosophes = nbPhilosophes;
		this.transport = transport;
		this.expediteur = expediteur;
		this.observateur = observateur == null ? Observateur.AUCUN : observateur;
		this.traces = traces;
		this.prefixe = "[P" + id + "]";
		// au départ, je détiens le jeton de MA fourchette Fi (version 0)
		jetonsDetenus.put(id, 0L);
		versionVue.put(id, 0L);
	}

	// =============== Règle d'attribution des fourchettes ===============

	public static int fourchetteGauche(int philosopherId) {
		return philosopherId;
	}

	public static int fourchetteDroite(int philosopherId, int n) {
		return (philosopherId % n) + 1;
	}

	private boolean aBesoinDe(int philosopherId, int fourchette) {
		return fourchetteGauche(philosopherId) == fourchette || fourchetteDroite(philosopherId, nbPhilosophes) == fourchette;
	}

	// =============== Côté "mon cycle" ===============

	/** J'ai faim : je crée une demande horodatée et je la diffuse à tous. */
	public void demanderFourchettes() {
		verrou.lock();
		try {
			if (etat != PhilosopherState.THINKING) {
				return;
			}
			horloge++;
			maDemande = new Demande(id, horloge);
			etat = PhilosopherState.HUNGRY;
			debutAttenteNs = System.nanoTime();
			trace("A FAIM, demande " + maDemande + " diffusee a tous");
			observateur.changementEtat(id, "HUNGRY", horloge);
			diffuserMaDemande();
			reevaluer();
		} finally {
			verrou.unlock();
		}
	}

	/**
	 * Attend de pouvoir manger. Si l'attente dépasse delaiRenvoiMs, la demande est rediffusée
	 * (même horodatage : elle garde sa priorité). Renvoie false si le délai total est dépassé.
	 */
	public boolean attendreFourchettes(long delaiRenvoiMs, long delaiTotalMs) throws InterruptedException {
		long fin = System.nanoTime() + TimeUnit.MILLISECONDS.toNanos(delaiTotalMs);
		verrou.lock();
		try {
			while (etat == PhilosopherState.HUNGRY) {
				long reste = fin - System.nanoTime();
				if (reste <= 0) {
					return false;
				}
				long attente = Math.min(reste, TimeUnit.MILLISECONDS.toNanos(delaiRenvoiMs));
				if (changement.awaitNanos(attente) <= 0 && etat == PhilosopherState.HUNGRY) {
					trace("attend depuis longtemps : RENVOI de la demande " + maDemande);
					diffuserMaDemande();
					reevaluer();
				}
			}
			return etat == PhilosopherState.EATING;
		} finally {
			verrou.unlock();
		}
	}

	/** Fin du repas : j'oublie ma demande, je préviens tout le monde, et je donne mes jetons à qui les attend. */
	public void terminerRepas() {
		verrou.lock();
		try {
			if (etat != PhilosopherState.EATING) {
				return;
			}
			horloge++;
			long ts = maDemande.horodatage();
			monDernierFini = ts;
			maDemande = null;
			etat = PhilosopherState.THINKING;
			trace("A FINI de manger, rend la main (jetons " + jetonsDetenus.keySet() + ")");
			observateur.changementEtat(id, "DONE", horloge);
			MessageFin fin = new MessageFin(id, ts, horloge);
			for (int autre = 1; autre <= nbPhilosophes; autre++) {
				if (autre != id) {
					final int dest = autre;
					expediteur.envoyer("FIN->P" + dest, () -> transport.envoyerFin(dest, fin));
				}
			}
			reevaluer();
		} finally {
			verrou.unlock();
		}
	}

	// =============== Côté "messages reçus" (appelé par le contrôleur HTTP) ===============

	public void recevoirDemande(MessageDemande m) {
		verrou.lock();
		try {
			majHorloge(m.horloge());
			int pid = m.philosopherId();
			if (pid == id || m.horodatage() <= dernierFini.getOrDefault(pid, -1L)) {
				return; // demande déjà terminée (message en retard) : on l'ignore
			}
			Demande d = new Demande(pid, m.horodatage());
			Demande ancienne = demandesRecues.get(pid);
			if (ancienne == null || ancienne.horodatage() < d.horodatage()) {
				demandesRecues.put(pid, d);
				trace("recoit demande " + d);
			}
			reevaluer();
		} finally {
			verrou.unlock();
		}
	}

	public void recevoirFin(MessageFin m) {
		verrou.lock();
		try {
			majHorloge(m.horloge());
			int pid = m.philosopherId();
			dernierFini.merge(pid, m.horodatage(), Math::max);
			Demande d = demandesRecues.get(pid);
			if (d != null && d.horodatage() <= m.horodatage()) {
				demandesRecues.remove(pid);
			}
			reevaluer();
		} finally {
			verrou.unlock();
		}
	}

	public void recevoirJeton(MessageJeton m) {
		verrou.lock();
		try {
			majHorloge(m.horloge());
			int f = m.fourchetteId();
			if (m.version() <= versionVue.getOrDefault(f, -1L)) {
				doublonsIgnores++;
				trace("jeton F" + f + " v" + m.version() + " deja vu : DOUBLON ignore");
				return;
			}
			versionVue.put(f, m.version());
			jetonsDetenus.put(f, m.version());
			trace("RECOIT jeton F" + f + " (v" + m.version() + ") de P" + m.emetteurId());
			if (maDemande == null && monDernierFini >= 0) {
				// on me donne un jeton alors que je n'ai rien demandé : l'émetteur n'a sans doute pas
				// reçu ma FIN. Je la lui renvoie pour qu'il oublie mon ancienne demande.
				MessageFin fin = new MessageFin(id, monDernierFini, horloge);
				int dest = m.emetteurId();
				expediteur.envoyer("FIN(renvoi)->P" + dest, () -> transport.envoyerFin(dest, fin));
			}
			reevaluer();
		} finally {
			verrou.unlock();
		}
	}

	// =============== Cœur du protocole ===============

	/** Appelée après chaque événement, verrou tenu. Applique la règle des jetons. */
	private void reevaluer() {
		if (etat == PhilosopherState.EATING) {
			return; // on ne cède rien pendant le repas
		}
		for (Integer f : new ArrayList<>(jetonsDetenus.keySet())) {
			Demande prioritaire = demandePrioritairePour(f);
			if (prioritaire == null || prioritaire.philosopherId() == id) {
				continue; // personne n'en a besoin, ou c'est moi le plus ancien : je garde
			}
			donnerJeton(f, prioritaire.philosopherId());
		}
		if (etat == PhilosopherState.HUNGRY
				&& jetonsDetenus.containsKey(fourchetteGauche(id))
				&& jetonsDetenus.containsKey(fourchetteDroite(id, nbPhilosophes))) {
			commencerAManger();
		}
	}

	/** La plus ancienne demande (la mienne comprise) qui a besoin de la fourchette f. */
	private Demande demandePrioritairePour(int f) {
		Demande meilleure = null;
		if (maDemande != null && aBesoinDe(id, f)) {
			meilleure = maDemande;
		}
		for (Demande d : demandesRecues.values()) {
			if (aBesoinDe(d.philosopherId(), f) && d.prioritaireSur(meilleure)) {
				meilleure = d;
			}
		}
		return meilleure;
	}

	private void donnerJeton(int f, int destinataire) {
		long version = jetonsDetenus.remove(f) + 1; // le jeton quitte mon état AVANT l'envoi : je ne peux plus l'utiliser
		versionVue.put(f, version);
		horloge++;
		jetonsEnvoyes++;
		MessageJeton m = new MessageJeton(f, version, id, horloge);
		trace("DONNE jeton F" + f + " (v" + version + ") a P" + destinataire + " (demande plus ancienne)");
		expediteur.envoyer("JETON F" + f + "->P" + destinataire, () -> transport.envoyerJeton(destinataire, m));
	}

	private void commencerAManger() {
		etat = PhilosopherState.EATING;
		horloge++;
		long attente = TimeUnit.NANOSECONDS.toMillis(System.nanoTime() - debutAttenteNs);
		nbRepas++;
		attenteTotaleMs += attente;
		attenteMaxMs = Math.max(attenteMaxMs, attente);
		trace("MANGE avec F" + fourchetteGauche(id) + " + F" + fourchetteDroite(id, nbPhilosophes)
				+ " (demande " + maDemande + ", attente " + attente + " ms)");
		observateur.changementEtat(id, "EATING", horloge);
		changement.signalAll();
	}

	private void diffuserMaDemande() {
		MessageDemande m = new MessageDemande(id, maDemande.horodatage(), horloge);
		for (int autre = 1; autre <= nbPhilosophes; autre++) {
			if (autre != id) {
				final int dest = autre;
				expediteur.envoyer("DEMANDE->P" + dest, () -> transport.envoyerDemande(dest, m));
			}
		}
	}

	private void majHorloge(long recue) {
		horloge = Math.max(horloge, recue) + 1; // règle de Lamport à la réception
	}

	private void trace(String texte) {
		if (traces) {
			System.out.println(prefixe + " h=" + horloge + " " + texte);
		}
	}

	// =============== Lecture de l'état (endpoint /protocole/etat et tests) ===============

	public PhilosopherState getEtat() {
		verrou.lock();
		try {
			return etat;
		} finally {
			verrou.unlock();
		}
	}

	public long getHorloge() {
		verrou.lock();
		try {
			return horloge;
		} finally {
			verrou.unlock();
		}
	}

	public int getNbRepas() {
		verrou.lock();
		try {
			return nbRepas;
		} finally {
			verrou.unlock();
		}
	}

	public long getAttenteMaxMs() {
		verrou.lock();
		try {
			return attenteMaxMs;
		} finally {
			verrou.unlock();
		}
	}

	public List<Integer> getJetons() {
		verrou.lock();
		try {
			return new ArrayList<>(jetonsDetenus.keySet());
		} finally {
			verrou.unlock();
		}
	}

	public Map<String, Object> resume() {
		verrou.lock();
		try {
			Map<String, Object> r = new LinkedHashMap<>();
			r.put("philosophe", id);
			r.put("etat", etat);
			r.put("horloge", horloge);
			r.put("fourchettes", List.of(fourchetteGauche(id), fourchetteDroite(id, nbPhilosophes)));
			r.put("jetonsDetenus", new ArrayList<>(jetonsDetenus.keySet()));
			r.put("maDemande", maDemande == null ? null : maDemande.toString());
			r.put("demandesRecues", demandesRecues.values().stream().sorted().map(Demande::toString).toList());
			r.put("nbRepas", nbRepas);
			r.put("attenteMoyenneMs", nbRepas == 0 ? 0 : attenteTotaleMs / nbRepas);
			r.put("attenteMaxMs", attenteMaxMs);
			r.put("jetonsEnvoyes", jetonsEnvoyes);
			r.put("doublonsIgnores", doublonsIgnores);
			r.put("echecsEnvoi", expediteur.getEchecs());
			return r;
		} finally {
			verrou.unlock();
		}
	}
}
