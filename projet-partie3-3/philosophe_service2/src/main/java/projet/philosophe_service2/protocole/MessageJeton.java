package projet.philosophe_service2.protocole;

/**
 * POST /protocole/jeton : transfert du jeton de la fourchette fourchetteId.
 * version augmente à chaque transfert : un jeton reçu deux fois (renvoi après un délai dépassé)
 * a une version déjà vue et il est ignoré.
 */
public record MessageJeton(int fourchetteId, long version, int emetteurId, long horloge) {
}
