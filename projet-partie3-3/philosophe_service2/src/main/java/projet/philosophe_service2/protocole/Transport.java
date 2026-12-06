package projet.philosophe_service2.protocole;

/**
 * Envoi d'un message à un autre philosophe. Lève une exception si l'envoi échoue
 * (philosophe injoignable, délai dépassé...). L'Expediteur se charge de réessayer.
 * En production : TransportHttp. Dans les tests : un transport en mémoire.
 */
public interface Transport {

	void envoyerDemande(int destinataire, MessageDemande message) throws Exception;

	void envoyerFin(int destinataire, MessageFin message) throws Exception;

	void envoyerJeton(int destinataire, MessageJeton message) throws Exception;
}
