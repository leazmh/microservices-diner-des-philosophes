package projet.superviseur_service.philosophe;

public class Fourchette {

	private int fourchetteId;
	private boolean disponible;
	private int philosopherId; // 0 = personne

	//Constructeur
	public Fourchette(int fourchetteId, boolean disponible, int philosopherId) {
		super();
		this.fourchetteId = fourchetteId;
		this.disponible = disponible;
		this.philosopherId = philosopherId;
	}

	public Fourchette() {
	}

	//Getters et setters
	public int getFourchetteId() {
		return fourchetteId;
	}
	public void setFourchetteId(int fourchetteId) {
		this.fourchetteId = fourchetteId;
	}
	public boolean isDisponible() {
		return disponible;
	}
	public void setDisponible(boolean disponible) {
		this.disponible = disponible;
	}
	public int getPhilosopherId() {
		return philosopherId;
	}
	public void setPhilosopherId(int philosopherId) {
		this.philosopherId = philosopherId;
	}

	// Prendre la fourchette SANS revérifier qu'elle est libre :
	// la vérification est faite avant, dans la section critique du gestionnaire.
	// C'est justement l'écart entre "vérifier" et "prendre" qui crée la condition de course en 3.1.
	public void prendre(int philosopherId) {
		this.disponible = false;
		this.philosopherId = philosopherId;
	}

	public void rendreFourchette() {
		this.disponible = true; // la fourchette est de nouveau disponible
		this.philosopherId = 0; // elle n'appartient plus a personne
	}

	public boolean estTenuePar(int philosopherId) {
		return !disponible && this.philosopherId == philosopherId;
	}

	// copie pour l'affichage (on ne renvoie pas l'objet partage lui-meme)
	public Fourchette copie() {
		return new Fourchette(fourchetteId, disponible, philosopherId);
	}
}
