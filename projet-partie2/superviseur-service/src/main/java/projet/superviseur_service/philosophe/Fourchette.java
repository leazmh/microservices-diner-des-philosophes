package projet.superviseur_service.philosophe;

public class Fourchette {

	private int fourchetteId;
	private boolean disponible;
	private int philosopherId;
	
	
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
	
	public boolean prendreFourchette(int philosopherId) {
		if(disponible) {
			disponible=false;
			this.philosopherId=philosopherId;
			return true;
		}
		return false;
	}
	
	public void rendreFourchette() {
		this.disponible=true; // disponible redevient true pour indiquer que la fourchette est de nouveau disponible
		this.philosopherId=0; // la fourchette n'appartient plus au philosophe
		
	}
	

}
