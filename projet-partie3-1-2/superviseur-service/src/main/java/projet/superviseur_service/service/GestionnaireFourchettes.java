package projet.superviseur_service.service;

import java.util.ArrayList;
import java.util.List;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.concurrent.locks.ReentrantLock;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;

import projet.superviseur_service.philosophe.Fourchette;

/**
 * Gère l'état partagé des fourchettes (parties 3.1 et 3.2).
 *
 * Table circulaire de N philosophes : le philosophe i utilise
 * la fourchette i (gauche) et la fourchette (i % N) + 1 (droite).
 * Exemple avec N = 5 : P5 utilise F5 et F1.
 *
 * superviseur.verrou=false -> 3.1 : aucune protection, plusieurs threads HTTP
 *                             peuvent exécuter la section critique en même temps.
 * superviseur.verrou=true  -> 3.2 : la section critique est protégée par un ReentrantLock.
 */
@Service
public class GestionnaireFourchettes {

	private final int nbPhilosophes;
	private final boolean verrouActif;
	private final long pauseMs;

	// fourchettes[1..N] : la case 0 n'est pas utilisée pour garder les mêmes numéros que le sujet
	private final Fourchette[] fourchettes;

	// Le verrou de la partie 3.2 ("true" = équitable : les threads attendent leur tour dans l'ordre d'arrivée)
	private final ReentrantLock verrou = new ReentrantLock(true);

	// --- Instruments de mesure (ne font pas partie de la solution) ---
	// nombre de philosophes qui croient tenir chaque fourchette : si > 1, c'est une violation
	private final AtomicInteger[] tenants;
	private final AtomicInteger conflits = new AtomicInteger();
	// philosophes à qui on a dit "ACCORDE" et qui n'ont pas encore libéré
	private final Set<Integer> mangeurs = ConcurrentHashMap.newKeySet();

	@Autowired
	public GestionnaireFourchettes(
			@Value("${superviseur.nb-philosophes:5}") int nbPhilosophes,
			@Value("${superviseur.verrou:false}") boolean verrouActif,
			@Value("${superviseur.pause-ms:50}") long pauseMs) {
		if (nbPhilosophes < 2) {
			throw new IllegalArgumentException("Il faut au moins 2 philosophes");
		}
		this.nbPhilosophes = nbPhilosophes;
		this.verrouActif = verrouActif;
		this.pauseMs = pauseMs;
		this.fourchettes = new Fourchette[nbPhilosophes + 1];
		this.tenants = new AtomicInteger[nbPhilosophes + 1];
		for (int i = 1; i <= nbPhilosophes; i++) {
			fourchettes[i] = new Fourchette(i, true, 0);
			tenants[i] = new AtomicInteger();
		}
		System.out.println("[SUPERVISEUR] " + nbPhilosophes + " philosophes, verrou="
				+ (verrouActif ? "ACTIF (3.2)" : "INACTIF (3.1)") + ", pause=" + pauseMs + " ms");
	}

	public int fourchetteGauche(int philosopherId) {
		return philosopherId;
	}

	public int fourchetteDroite(int philosopherId) {
		return (philosopherId % nbPhilosophes) + 1; // modulo N : P_N reprend F1
	}

	/** Le philosophe demande ses DEUX fourchettes en une seule fois : tout ou rien. */
	public boolean demanderFourchettes(int philosopherId) {
		verifierId(philosopherId);
		if (verrouActif) {
			verrou.lock();
			try {
				return reserverLesDeux(philosopherId);
			} finally {
				verrou.unlock(); // toujours dans un finally, même en cas d'exception
			}
		}
		return reserverLesDeux(philosopherId);
	}

	/** Le philosophe a fini de manger : il rend ses deux fourchettes. */
	public void libererFourchettes(int philosopherId) {
		verifierId(philosopherId);
		if (verrouActif) {
			verrou.lock();
			try {
				rendreLesDeux(philosopherId);
			} finally {
				verrou.unlock();
			}
		} else {
			rendreLesDeux(philosopherId);
		}
	}

	// ================= SECTION CRITIQUE =================
	// vérifier F_i et F_i+1 -> les deux sont libres ? -> oui : réserver les deux / non : refuser
	private boolean reserverLesDeux(int id) {
		Fourchette gauche = fourchettes[fourchetteGauche(id)];
		Fourchette droite = fourchettes[fourchetteDroite(id)];

		if (gauche.estTenuePar(id) && droite.estTenuePar(id)) {
			return true; // il les a déjà (demande répétée)
		}

		// 1) vérifier
		boolean deuxLibres = gauche.isDisponible() && droite.isDisponible();
		if (!deuxLibres) {
			System.out.println("[SUPERVISEUR] P" + id + " REFUSE  (" + decrire(gauche) + ", " + decrire(droite) + ")");
			return false;
		}

		// Pause artificielle entre "vérifier" et "réserver" pour rendre la course visible.
		// Sans verrou, un autre thread peut vérifier pendant ce temps et voir les fourchettes encore libres.
		pause();

		// 2) réserver les deux
		gauche.prendre(id);
		droite.prendre(id);

		mangeurs.add(id);
		controlerExclusivite(gauche.getFourchetteId(), id);
		controlerExclusivite(droite.getFourchetteId(), id);
		System.out.println("[SUPERVISEUR] P" + id + " ACCORDE (F" + gauche.getFourchetteId() + " + F"
				+ droite.getFourchetteId() + ")");
		return true;
	}

	private void rendreLesDeux(int id) {
		if (!mangeurs.remove(id)) {
			return; // il ne mangeait pas : rien à rendre
		}
		for (int numero : new int[] { fourchetteGauche(id), fourchetteDroite(id) }) {
			tenants[numero].decrementAndGet();
			Fourchette f = fourchettes[numero];
			// on ne rend que si c'est bien lui qui est noté comme propriétaire
			// (sans verrou, un autre philosophe a pu "l'écraser")
			if (f.estTenuePar(id)) {
				f.rendreFourchette();
			}
		}
		System.out.println("[SUPERVISEUR] P" + id + " LIBERE  (F" + fourchetteGauche(id) + " + F"
				+ fourchetteDroite(id) + ")");
	}
	// ====================================================

	private String decrire(Fourchette f) {
		return "F" + f.getFourchetteId() + (f.isDisponible() ? " libre" : " tenue par P" + f.getPhilosopherId());
	}

	private void controlerExclusivite(int numero, int id) {
		int n = tenants[numero].incrementAndGet();
		if (n > 1) {
			conflits.incrementAndGet();
			System.out.println("[SUPERVISEUR] !!! CONFLIT : F" + numero + " utilisee par " + n
					+ " philosophes en meme temps (dernier : P" + id + ")");
		}
	}

	private void pause() {
		if (pauseMs <= 0) {
			return;
		}
		try {
			Thread.sleep(pauseMs);
		} catch (InterruptedException e) {
			Thread.currentThread().interrupt();
		}
	}

	private void verifierId(int id) {
		if (id < 1 || id > nbPhilosophes) {
			throw new IllegalArgumentException("Philosophe " + id + " inconnu (ids de 1 a " + nbPhilosophes + ")");
		}
	}

	// --- lecture de l'état, pour les endpoints et les tests ---

	public List<Fourchette> getFourchettes() {
		List<Fourchette> copie = new ArrayList<>();
		for (int i = 1; i <= nbPhilosophes; i++) {
			copie.add(fourchettes[i].copie());
		}
		return copie;
	}

	public int getConflits() {
		return conflits.get();
	}

	public boolean isVerrouActif() {
		return verrouActif;
	}

	public int getNbPhilosophes() {
		return nbPhilosophes;
	}
}
