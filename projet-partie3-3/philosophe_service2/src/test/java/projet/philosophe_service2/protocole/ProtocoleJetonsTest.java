package projet.philosophe_service2.protocole;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.ArrayList;
import java.util.List;
import java.util.Random;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicInteger;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;

import projet.philosophe_service2.philosophestate.PhilosopherState;

/**
 * Tests du protocole 3.3 avec N philosophes dans le même processus.
 * Le "réseau" est simulé : messages asynchrones, délais aléatoires, et éventuellement
 * des pertes (échec d'envoi) et des doublons (message arrivé mais réponse perdue -> renvoyé).
 */
class ProtocoleJetonsTest {

	private final List<Expediteur> expediteurs = new ArrayList<>();

	@AfterEach
	void arreter() {
		expediteurs.forEach(Expediteur::arreter);
	}

	/** Réseau simulé entre les philosophes. */
	static class ReseauSimule implements Transport {
		ProtocoleJetons[] noeuds;
		final Random random = new Random(42);
		final double tauxPerte;     // l'envoi échoue avant d'arriver
		final double tauxDoublon;   // le message arrive mais l'émetteur croit à un échec -> il renvoie
		final AtomicInteger pertes = new AtomicInteger();
		final AtomicInteger doublons = new AtomicInteger();

		ReseauSimule(double tauxPerte, double tauxDoublon) {
			this.tauxPerte = tauxPerte;
			this.tauxDoublon = tauxDoublon;
		}

		private void reseau(Runnable livraison) throws Exception {
			double tirage;
			synchronized (random) {
				tirage = random.nextDouble();
			}
			Thread.sleep((long) (tirage * 3)); // délai réseau 0..3 ms
			if (tirage < tauxPerte) {
				pertes.incrementAndGet();
				throw new java.io.IOException("message perdu (simulation)");
			}
			livraison.run();
			if (tirage > 1 - tauxDoublon) {
				doublons.incrementAndGet();
				throw new java.io.IOException("reponse perdue (simulation) : le message sera renvoye");
			}
		}

		public void envoyerDemande(int d, MessageDemande m) throws Exception { reseau(() -> noeuds[d].recevoirDemande(m)); }
		public void envoyerFin(int d, MessageFin m) throws Exception { reseau(() -> noeuds[d].recevoirFin(m)); }
		public void envoyerJeton(int d, MessageJeton m) throws Exception { reseau(() -> noeuds[d].recevoirJeton(m)); }
	}

	/** Contrôle global de l'exclusivité : combien de philosophes mangent avec chaque fourchette. */
	static class Controleur implements Observateur {
		final int n;
		final AtomicInteger[] utilisateurs;
		final AtomicInteger violations = new AtomicInteger();
		final AtomicInteger mangeursSimultanesMax = new AtomicInteger();
		final AtomicInteger mangeurs = new AtomicInteger();

		Controleur(int n) {
			this.n = n;
			utilisateurs = new AtomicInteger[n + 1];
			for (int i = 0; i <= n; i++) utilisateurs[i] = new AtomicInteger();
		}

		public void changementEtat(int id, String evt, long h) {
			int g = ProtocoleJetons.fourchetteGauche(id), d = ProtocoleJetons.fourchetteDroite(id, n);
			if ("EATING".equals(evt)) {
				if (utilisateurs[g].incrementAndGet() > 1 | utilisateurs[d].incrementAndGet() > 1) {
					violations.incrementAndGet();
					System.out.println("!!! VIOLATION : P" + id + " mange avec une fourchette deja utilisee");
				}
				mangeursSimultanesMax.accumulateAndGet(mangeurs.incrementAndGet(), Math::max);
			} else if ("DONE".equals(evt)) {
				utilisateurs[g].decrementAndGet();
				utilisateurs[d].decrementAndGet();
				mangeurs.decrementAndGet();
			}
		}
	}

	private ProtocoleJetons[] creerTable(int n, ReseauSimule reseau, Controleur controleur, boolean traces) {
		ProtocoleJetons[] noeuds = new ProtocoleJetons[n + 1];
		for (int i = 1; i <= n; i++) {
			Expediteur e = new Expediteur("[P" + i + "]", 2, 2, 20);
			expediteurs.add(e);
			noeuds[i] = new ProtocoleJetons(i, n, reseau, e, controleur, traces);
		}
		reseau.noeuds = noeuds;
		return noeuds;
	}

	// ---------------------------------------------------------------------

	@Test
	void ordreTotalDesDemandes() {
		Demande a = new Demande(3, 5), b = new Demande(1, 7), c = new Demande(1, 5);
		assertTrue(a.prioritaireSur(b), "horodatage plus petit = plus ancienne = prioritaire");
		assertTrue(c.prioritaireSur(a), "meme horodatage : le plus petit id passe en premier");
		assertTrue(a.prioritaireSur(null));
	}

	@Test
	void regleAttributionCirculaire() {
		assertEquals(1, ProtocoleJetons.fourchetteGauche(1));
		assertEquals(2, ProtocoleJetons.fourchetteDroite(1, 5));
		assertEquals(1, ProtocoleJetons.fourchetteDroite(5, 5)); // P5 utilise F5 et F1
	}

	@Test
	void horlogeDeLamportALaReception() {
		ReseauSimule reseau = new ReseauSimule(0, 0);
		ProtocoleJetons[] t = creerTable(3, reseau, null, false);
		t[1].recevoirDemande(new MessageDemande(2, 10, 10));
		assertEquals(11, t[1].getHorloge()); // max(0, 10) + 1
	}

	@Test
	void unJetonRecuDeuxFoisEstIgnore() {
		ReseauSimule reseau = new ReseauSimule(0, 0);
		ProtocoleJetons[] t = creerTable(3, reseau, null, false);
		t[1].recevoirJeton(new MessageJeton(2, 1, 2, 1));
		t[1].recevoirJeton(new MessageJeton(2, 1, 2, 1)); // doublon (même version)
		assertEquals(List.of(1, 2), t[1].getJetons());
		assertEquals(1, ((Number) t[1].resume().get("doublonsIgnores")).intValue());
	}

	/** Deux voisins ont faim en même temps : la demande la plus ancienne mange d'abord, puis l'autre. */
	@Test
	void deuxDemandesSimultanees() throws Exception {
		ReseauSimule reseau = new ReseauSimule(0, 0);
		Controleur c = new Controleur(3);
		ProtocoleJetons[] t = creerTable(3, reseau, c, true);
		t[1].demanderFourchettes(); // P1@1
		t[2].demanderFourchettes(); // P2@1 : même horodatage, P1 passe avant (id plus petit)
		assertTrue(t[1].attendreFourchettes(1000, 5000));
		assertEquals(PhilosopherState.HUNGRY, t[2].getEtat());
		t[1].terminerRepas();
		assertTrue(t[2].attendreFourchettes(1000, 5000));
		t[2].terminerRepas();
		assertEquals(0, c.violations.get());
	}

	/** Le test principal : N philosophes qui veulent manger en même temps, beaucoup de fois. */
	private void simulation(int n, int repasParPhilosophe, ReseauSimule reseau, String nom) throws Exception {
		Controleur controleur = new Controleur(n);
		ProtocoleJetons[] t = creerTable(n, reseau, controleur, false);
		ExecutorService pool = Executors.newFixedThreadPool(n);
		CountDownLatch depart = new CountDownLatch(1);
		List<Future<?>> fins = new ArrayList<>();
		long debut = System.currentTimeMillis();
		for (int i = 1; i <= n; i++) {
			ProtocoleJetons p = t[i];
			fins.add(pool.submit(() -> {
				depart.await();
				Random r = new Random();
				for (int k = 0; k < repasParPhilosophe; k++) {
					p.demanderFourchettes();
					if (!p.attendreFourchettes(200, 20_000)) {
						throw new AssertionError("P bloque : interblocage ou famine ?");
					}
					Thread.sleep(r.nextInt(3));  // manger
					p.terminerRepas();
					Thread.sleep(r.nextInt(2));  // penser
				}
				return null;
			}));
		}
		depart.countDown(); // tout le monde a faim en même temps
		for (Future<?> f : fins) {
			f.get(60, TimeUnit.SECONDS); // échoue en cas d'interblocage
		}
		pool.shutdownNow();
		long duree = System.currentTimeMillis() - debut;

		StringBuilder sb = new StringBuilder("[TEST 3.3 " + nom + "] " + n + " philosophes x " + repasParPhilosophe
				+ " repas en " + duree + " ms, violations=" + controleur.violations.get() + ", max mangeant ensemble="
				+ controleur.mangeursSimultanesMax.get() + ", messages perdus=" + reseau.pertes.get() + ", doublons="
				+ reseau.doublons.get() + "\n");
		for (int i = 1; i <= n; i++) {
			sb.append("   P").append(i).append(" : ").append(t[i].getNbRepas()).append(" repas, attente max ")
					.append(t[i].getAttenteMaxMs()).append(" ms, jetons a la fin ").append(t[i].getJetons()).append('\n');
		}
		System.out.println(sb);

		assertEquals(0, controleur.violations.get(), "une fourchette a ete utilisee par deux philosophes");
		assertTrue(controleur.mangeursSimultanesMax.get() <= n / 2);
		int totalJetons = 0;
		for (int i = 1; i <= n; i++) {
			assertEquals(repasParPhilosophe, t[i].getNbRepas());
			totalJetons += t[i].getJetons().size();
		}
		// attendre la fin des derniers envois puis vérifier qu'aucun jeton n'a été perdu ni dupliqué
		long limite = System.currentTimeMillis() + 5000;
		while (System.currentTimeMillis() < limite) {
			totalJetons = 0;
			for (int i = 1; i <= n; i++) totalJetons += t[i].getJetons().size();
			if (totalJetons == n) break;
			Thread.sleep(20);
		}
		assertEquals(n, totalJetons, "il doit rester exactement un jeton par fourchette");
	}

	@Test
	void cinqPhilosophesSimultanes_reseauFiable() throws Exception {
		simulation(5, 50, new ReseauSimule(0, 0), "reseau fiable");
	}

	@Test
	void cinqPhilosophesSimultanes_avecPertesEtDoublons() throws Exception {
		simulation(5, 30, new ReseauSimule(0.15, 0.10), "15% pertes + 10% doublons");
	}

	@Test
	void huitPhilosophes() throws Exception {
		simulation(8, 30, new ReseauSimule(0.05, 0.05), "8 philosophes");
	}

	/** Équité : sur une même durée, aucun philosophe ne mange beaucoup moins que les autres. */
	@Test
	void equite() throws Exception {
		int n = 5;
		ReseauSimule reseau = new ReseauSimule(0, 0);
		ProtocoleJetons[] t = creerTable(n, reseau, new Controleur(n), false);
		ExecutorService pool = Executors.newFixedThreadPool(n);
		for (int i = 1; i <= n; i++) {
			ProtocoleJetons p = t[i];
			pool.submit(() -> {
				try {
					while (!Thread.currentThread().isInterrupted()) {
						p.demanderFourchettes();
						p.attendreFourchettes(200, 20_000);
						Thread.sleep(2);
						p.terminerRepas();
						// pas de pause : chacun redemande immédiatement (pire cas pour l'équité)
					}
				} catch (InterruptedException e) {
					Thread.currentThread().interrupt();
				}
				return null;
			});
		}
		Thread.sleep(3000);
		pool.shutdownNow();
		int min = Integer.MAX_VALUE, max = 0;
		StringBuilder sb = new StringBuilder("[TEST 3.3 equite] repas en 3 s :");
		for (int i = 1; i <= n; i++) {
			int r = t[i].getNbRepas();
			min = Math.min(min, r);
			max = Math.max(max, r);
			sb.append(" P").append(i).append('=').append(r);
		}
		System.out.println(sb);
		assertTrue(min > 0, "un philosophe n'a jamais mange : famine");
		assertTrue(min >= max * 0.7, "ecart trop grand entre philosophes : min=" + min + " max=" + max);
	}
}
