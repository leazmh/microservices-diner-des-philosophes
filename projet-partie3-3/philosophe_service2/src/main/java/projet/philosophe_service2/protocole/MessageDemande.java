package projet.philosophe_service2.protocole;

/** POST /protocole/demande : "j'ai faim". horloge = horloge de Lamport de l'émetteur au moment de l'envoi. */
public record MessageDemande(int philosopherId, long horodatage, long horloge) {
}
