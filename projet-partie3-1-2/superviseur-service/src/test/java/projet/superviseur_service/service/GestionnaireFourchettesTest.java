package projet.superviseur_service.service;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.TimeUnit;

import org.junit.jupiter.api.Test;

/**
 * Tests des parties 3.1 (sans verrou) et 3.2 (avec verrou).
 * On simule les threads de Tomcat : plusieurs philosophes demandent leurs fourchettes
 * EXACTEMENT au même moment (grâce à un CountDownLatch "départ").
 */
class GestionnaireFourchettesTest {

	private static final int N = 5;
	private static final int TOURS = 20;

	@Test
	void tableCirculaire() {
		GestionnaireFourchettes g = new GestionnaireFourchettes(N, true, 0);
		assertEquals(1, g.fourchetteGauche(1));
		assertEquals(2, g.fourchetteDroite(1));
		assertEquals(5, g.fourchetteGauche(5));
		assertEquals(1, g.fourchetteDroite(5)); // P5 partage F1 avec P1
	}

	@Test
	void unVoisinEstRefuseTantQueLAutreMange() {
		GestionnaireFourchettes g = new GestionnaireFourchettes(N, true, 0);
		assertTrue(g.demanderFourchettes(1));  // P1 prend F1 et F2
		assertFalse(g.demanderFourchettes(2)); // P2 a besoin de F2 : refusé
		assertFalse(g.demanderFourchettes(5)); // P5 a besoin de F1 : refusé
		assertTrue(g.demanderFourchettes(3));  // P3 (F3, F4) n'est pas voisin de P1 : accordé
		g.libererFourchettes(1);
		assertFalse(g.demanderFourchettes(2)); // F2 est revenue, mais F3 est encore tenue par P3
		g.libererFourchettes(3);
		assertTrue(g.demanderFourchettes(2));  // F2 et F3 libres : accordé
	}

	@Test
	void idInconnuRefuse() {
		GestionnaireFourchettes g = new GestionnaireFourchettes(N, true, 0);
		try {
			g.demanderFourchettes(6);
			throw new AssertionError("un id hors de 1..N doit etre refuse");
		} catch (IllegalArgumentException attendu) {
			// ok
		}
	}

	/** 3.1 : sans verrou, P1 et P2 (qui partagent F2) peuvent obtenir F2 tous les deux. */
	@Test
	void sansVerrou_laConditionDeCourseApparait() throws Exception {
		GestionnaireFourchettes g = new GestionnaireFourchettes(N, false, 20);
		int doublesAccords = deuxVoisinsEnMemeTemps(g);

		System.out.println("[TEST 3.1] sans verrou : " + doublesAccords + "/" + TOURS
				+ " tours ou P1 ET P2 ont obtenu F2, conflits detectes = " + g.getConflits());
		assertTrue(g.getConflits() > 0, "sans verrou, on s'attend a voir au moins un conflit");
	}

	/** 3.2 : avec verrou, jamais deux voisins ne mangent ensemble. */
	@Test
	void avecVerrou_aucunConflit() throws Exception {
		GestionnaireFourchettes g = new GestionnaireFourchettes(N, true, 20);
		int doublesAccords = deuxVoisinsEnMemeTemps(g);

		System.out.println("[TEST 3.2] avec verrou : " + doublesAccords + "/" + TOURS
				+ " tours avec double accord, conflits detectes = " + g.getConflits());
		assertEquals(0, doublesAccords);
		assertEquals(0, g.getConflits());
	}

	/** 3.2 : les 5 philosophes en même temps, beaucoup de tours : toujours 0 conflit. */
	@Test
	void avecVerrou_cinqPhilosophesSimultanes() throws Exception {
		GestionnaireFourchettes g = new GestionnaireFourchettes(N, true, 1);
		ExecutorService pool = Executors.newFixedThreadPool(N);
		try {
			for (int tour = 0; tour < 50; tour++) {
				CountDownLatch depart = new CountDownLatch(1);
				List<Future<Boolean>> reponses = new ArrayList<>();
				for (int id = 1; id <= N; id++) {
					final int p = id;
					reponses.add(pool.submit(() -> {
						depart.await();
						return g.demanderFourchettes(p);
					}));
				}
				depart.countDown();
				int accordes = 0;
				for (Future<Boolean> r : reponses) {
					if (r.get(5, TimeUnit.SECONDS)) {
						accordes++;
					}
				}
				// sur une table de 5, au plus 2 philosophes peuvent manger en même temps
				assertTrue(accordes >= 1 && accordes <= 2, "accordes = " + accordes);
				for (int id = 1; id <= N; id++) {
					g.libererFourchettes(id);
				}
			}
		} finally {
			pool.shutdownNow();
		}
		assertEquals(0, g.getConflits());
	}

	/** P1 et P2 demandent en même temps, TOURS fois. Renvoie le nombre de tours où les deux ont dit "ACCORDE". */
	private int deuxVoisinsEnMemeTemps(GestionnaireFourchettes g) throws Exception {
		ExecutorService pool = Executors.newFixedThreadPool(2);
		int doublesAccords = 0;
		try {
			for (int tour = 0; tour < TOURS; tour++) {
				CountDownLatch depart = new CountDownLatch(1);
				Future<Boolean> p1 = pool.submit(() -> {
					depart.await();
					return g.demanderFourchettes(1);
				});
				Future<Boolean> p2 = pool.submit(() -> {
					depart.await();
					return g.demanderFourchettes(2);
				});
				depart.countDown(); // top départ : les deux threads partent ensemble
				boolean ok1 = p1.get(5, TimeUnit.SECONDS);
				boolean ok2 = p2.get(5, TimeUnit.SECONDS);
				if (ok1 && ok2) {
					doublesAccords++;
				}
				g.libererFourchettes(1);
				g.libererFourchettes(2);
			}
		} finally {
			pool.shutdownNow();
		}
		return doublesAccords;
	}
}
