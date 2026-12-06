package projet.monitor_service1.controller;

public class PhilosopherEvent {

	private int philospherId;
	protected String event;
	protected long logicalClock; // l'horloge qui va noter les events
	
	public PhilosopherEvent(int philospherId, String event, long logicalClock) {
		super();
		this.philospherId = philospherId;
		this.event = event;
		this.logicalClock = logicalClock;
	}
	
	public PhilosopherEvent() {}

	public int getPhilospherId() {
		return philospherId;
	}

	public void setPhilospherId(int philospherId) {
		this.philospherId = philospherId;
	}

	public String getEvent() {
		return event;
	}

	public void setEvent(String event) {
		this.event = event;
	}

	public long getLogicalClock() {
		return logicalClock;
	}

	public void setLogicalClock(long logicalClock) {
		this.logicalClock = logicalClock;
	}
	
}
