package projet.philosophe_service2.protocole;

/** POST /protocole/fin : "j'ai fini de manger, oubliez ma demande horodatée horodatage". */
public record MessageFin(int philosopherId, long horodatage, long horloge) {
}
