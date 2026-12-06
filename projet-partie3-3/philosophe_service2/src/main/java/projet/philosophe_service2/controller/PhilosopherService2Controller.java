package projet.philosophe_service2.controller;

import java.util.Random;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RestController;

import jakarta.annotation.PostConstruct;
import jakarta.annotation.PreDestroy;
import projet.philosophe_service2.protocole.ProtocoleJetons;

/** Le cycle de vie du philosophe : penser -> avoir faim -> manger -> penser... */
@RestController
public class PhilosopherService2Controller {

	private final ProtocoleJetons protocole;
	private final int philosopherId;
	private final boolean cycleActif;
	private final long delaiRenvoiMs;
	private final int penserMinMs, penserMaxMs, mangerMinMs, mangerMaxMs;
	private final Random random = new Random();
	private Thread thread;

	public PhilosopherService2Controller(ProtocoleJetons protocole,
			@Value("${philosopher.id}") int philosopherId,
			@Value("${philosophe.cycle.actif:true}") boolean cycleActif,
			@Value("${protocole.attente-avant-renvoi-ms:5000}") long delaiRenvoiMs,
			@Value("${philosophe.penser.min-ms:1000}") int penserMinMs,
			@Value("${philosophe.penser.max-ms:3000}") int penserMaxMs,
			@Value("${philosophe.manger.min-ms:1000}") int mangerMinMs,
			@Value("${philosophe.manger.max-ms:3000}") int mangerMaxMs) {
		this.protocole = protocole;
		this.philosopherId = philosopherId;
		this.cycleActif = cycleActif;
		this.delaiRenvoiMs = delaiRenvoiMs;
		this.penserMinMs = penserMinMs;
		this.penserMaxMs = penserMaxMs;
		this.mangerMinMs = mangerMinMs;
		this.mangerMaxMs = mangerMaxMs;
	}

	@GetMapping("/status")
	public String getStatus() {
		return "Philosophe" + philosopherId + " | Etat:" + protocole.getEtat() + " | Horloge: " + protocole.getHorloge()
				+ " | Repas: " + protocole.getNbRepas();
	}

	@PostConstruct
	public void startCycle() {
		if (!cycleActif) {
			return;
		}
		thread = new Thread(() -> {
			try {
				Thread.sleep(3000); // laisser aux autres philosophes le temps de démarrer
				while (!Thread.currentThread().isInterrupted()) {
					Thread.sleep(duree(penserMinMs, penserMaxMs)); // THINKING
					protocole.demanderFourchettes();                // HUNGRY : diffusion de la demande
					while (!protocole.attendreFourchettes(delaiRenvoiMs, Long.MAX_VALUE / 2_000_000)) {
						// on attend (avec renvois périodiques) jusqu'à avoir les deux jetons
					}
					Thread.sleep(duree(mangerMinMs, mangerMaxMs));  // EATING
					protocole.terminerRepas();                      // DONE : les jetons peuvent repartir
				}
			} catch (InterruptedException e) {
				Thread.currentThread().interrupt();
			}
		}, "philosophe-" + philosopherId);
		thread.setDaemon(true);
		thread.start();
	}

	@PreDestroy
	public void arreter() {
		if (thread != null) {
			thread.interrupt();
		}
	}

	private int duree(int min, int max) {
		return min + random.nextInt(Math.max(1, max - min));
	}
}
