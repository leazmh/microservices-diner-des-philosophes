package projet.philosophe_service2.protocole;

import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

import org.springframework.kafka.core.KafkaTemplate;

import projet.philosophe_service2.philosophestate.PhilosopherEvent;

/**
 * Publie HUNGRY / EATING / DONE vers Kafka pour le moniteur (comme en partie 2).
 * L'envoi se fait dans un thread à part : si Kafka est lent ou absent, le protocole n'est pas bloqué.
 */
public class ObservateurKafka implements Observateur {

	private final KafkaTemplate<String, PhilosopherEvent> kafkaTemplate;
	private final String topic;
	private final ExecutorService executeur = Executors.newSingleThreadExecutor(r -> {
		Thread t = new Thread(r, "kafka-envoi");
		t.setDaemon(true);
		return t;
	});

	public ObservateurKafka(KafkaTemplate<String, PhilosopherEvent> kafkaTemplate, String topic) {
		this.kafkaTemplate = kafkaTemplate;
		this.topic = topic;
	}

	@Override
	public void changementEtat(int philosopherId, String evenement, long horloge) {
		PhilosopherEvent event = new PhilosopherEvent(philosopherId, evenement, horloge);
		executeur.submit(() -> {
			try {
				kafkaTemplate.send(topic, Integer.toString(philosopherId), event);
			} catch (Exception e) {
				System.out.println("[KAFKA] evenement " + evenement + " non publie : " + e.getMessage());
			}
		});
	}
}
