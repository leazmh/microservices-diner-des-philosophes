package projet.philosophe_service2.philosophestate;

public class PhilosopherEating {

	private int nbFourchette;
	private Fourchette fourchette1;
	private Fourchette fourchette2;
	private PhilosopherState event;
	private int philosopherId;
	
	
	public PhilosopherEating(int philosopherId,int nbFourchette, Fourchette fourchette1, Fourchette fourchette2, PhilosopherState event) {
		super();
		this.nbFourchette = nbFourchette;
		this.fourchette1 = fourchette1;
		this.fourchette2 = fourchette2;
		this.event = event;
		this.philosopherId = philosopherId;
	}


	//Getters et Setters
	public int getNbFourchette() {
		return nbFourchette;
	}

	public void setNbFourchette(int nbFourchette) {
		this.nbFourchette = nbFourchette;
	}

	public PhilosopherState getEvent() {
		return event;
	}

	public void setEvent(PhilosopherState event) {
		this.event = event;
	}

	public Fourchette getFourchette2() {
		return fourchette2;
	}

	public void setFourchette2(Fourchette fourchette2) {
		this.fourchette2 = fourchette2;
	}

	public Fourchette getFourchette1() {
		return fourchette1;
	}

	public void setFourchette1(Fourchette fourchette1) {
		this.fourchette1 = fourchette1;
	}
	

	public int getPhilosopherId() {
		return philosopherId;
	}


	public void setPhilosopherId(int philosopherId) {
		this.philosopherId = philosopherId;
	}


	//Methodes
	public int calculerNbFourchette() {
		int count=0;
		if(fourchette1 !=null && fourchette1.isDisponible()) {
			count++;
		}
		if(fourchette2 !=null && fourchette2.isDisponible()) {
			count++;
		}
		return count;
	}
	
	//methode pour manger, on a besoin de connaitre le nb de fourchette
	public boolean manger() {
		if (fourchette1==null || fourchette2==null) {
			return false;
		}
		if(fourchette1.isDisponible() && fourchette2.isDisponible()) {
			boolean p1= fourchette1.prendreFourchette(this.philosopherId);
			boolean p2= fourchette2.prendreFourchette(this.philosopherId);
		if(p1 && p2) {
			this.nbFourchette=2;
			this.event=PhilosopherState.EATING;
			return true;
		}
		if(p1) {
			fourchette1.rendreFourchette();
		}
		if(p2) {
			fourchette2.rendreFourchette();
		}
		}
		
		this.nbFourchette=calculerNbFourchette();
		return false;
	}
	
	//une methode pour liberer les fourchettes
	public void repasTerminer() {
		if(fourchette1 != null) {
			fourchette1.rendreFourchette();
			
		}
		if(fourchette2 !=null) {
			fourchette2.rendreFourchette();
		}
		this.nbFourchette=0;
		this.event=PhilosopherState.DONE;
	}
	
}
