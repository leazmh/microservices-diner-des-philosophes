package projet.philosophe_service2.protocole;

/** Prévenu à chaque changement d'état (HUNGRY, EATING, DONE) : sert à publier vers Kafka pour le moniteur. */
@FunctionalInterface
public interface Observateur {

	void changementEtat(int philosopherId, String evenement, long horloge);

	Observateur AUCUN = (id, evt, h) -> { };
}
