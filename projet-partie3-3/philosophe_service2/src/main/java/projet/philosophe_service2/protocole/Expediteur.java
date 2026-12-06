package projet.philosophe_service2.protocole;

import java.util.concurrent.Executors;
import java.util.concurrent.ScheduledExecutorService;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicLong;

/**
 * Envoie les messages en arrière-plan, sans bloquer le protocole, et RÉESSAIE en cas d'échec
 * avec une attente qui double à chaque fois (délai initial, x2, x4... plafonné).
 * On n'abandonne jamais : un jeton perdu bloquerait sa fourchette pour toujours.
 */
public class Expediteur {

	@FunctionalInterface
	public interface Envoi {
		void executer() throws Exception;
	}

	private final ScheduledExecutorService executeur;
	private final long delaiInitialMs;
	private final long delaiMaxMs;
	private final String prefixe;
	private final AtomicLong echecs = new AtomicLong();

	public Expediteur(String prefixe, int nbThreads, long delaiInitialMs, long delaiMaxMs) {
		this.prefixe = prefixe;
		this.delaiInitialMs = delaiInitialMs;
		this.delaiMaxMs = delaiMaxMs;
		this.executeur = Executors.newScheduledThreadPool(nbThreads, r -> {
			Thread t = new Thread(r, prefixe + "-envoi");
			t.setDaemon(true);
			return t;
		});
	}

	public void envoyer(String description, Envoi envoi) {
		planifier(description, envoi, 1, 0);
	}

	private void planifier(String description, Envoi envoi, int tentative, long attenteMs) {
		if (executeur.isShutdown()) {
			return;
		}
		executeur.schedule(() -> {
			try {
				envoi.executer();
			} catch (Exception e) {
				echecs.incrementAndGet();
				long prochaine = Math.min(delaiMaxMs, delaiInitialMs << Math.min(tentative - 1, 20));
				System.out.println(prefixe + " echec envoi " + description + " (tentative " + tentative + ") : "
						+ e.getMessage() + " -> nouvel essai dans " + prochaine + " ms");
				planifier(description, envoi, tentative + 1, prochaine);
			}
		}, attenteMs, TimeUnit.MILLISECONDS);
	}

	public long getEchecs() {
		return echecs.get();
	}

	public void arreter() {
		executeur.shutdownNow();
	}
}
