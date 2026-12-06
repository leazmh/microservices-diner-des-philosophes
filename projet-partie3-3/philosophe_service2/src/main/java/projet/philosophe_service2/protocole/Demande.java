package projet.philosophe_service2.protocole;

/**
 * Une demande horodatée : "le philosophe philosopherId a faim depuis l'instant horodatage (horloge de Lamport)".
 * Ordre total : d'abord l'horodatage, puis l'id pour départager deux demandes "simultanées".
 * Tous les philosophes classent donc les demandes exactement dans le même ordre.
 */
public record Demande(int philosopherId, long horodatage) implements Comparable<Demande> {

	@Override
	public int compareTo(Demande autre) {
		if (horodatage != autre.horodatage) {
			return Long.compare(horodatage, autre.horodatage);
		}
		return Integer.compare(philosopherId, autre.philosopherId);
	}

	/** vrai si cette demande est plus ancienne (donc prioritaire) que l'autre */
	public boolean prioritaireSur(Demande autre) {
		return autre == null || compareTo(autre) < 0;
	}

	@Override
	public String toString() {
		return "P" + philosopherId + "@" + horodatage;
	}
}
