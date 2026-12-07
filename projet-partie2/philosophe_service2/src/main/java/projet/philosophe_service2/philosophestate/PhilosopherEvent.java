package projet.philosophe_service2.philosophestate;

public class PhilosopherEvent {

	private Integer philosopherId;
	protected String event;
	protected long logicalClock; // l'horloge qui va noter les events
	
	public PhilosopherEvent(Integer philosopherId, String event, long logicalClock) {
		super();
		this.philosopherId = philosopherId;
		this.event = event;
		this.logicalClock = logicalClock;
	}
	
	public PhilosopherEvent() {}

	public Integer getPhilosopherId() {
		return philosopherId;
	}

	public void setPhilosopherId(Integer philosopherId) {
		this.philosopherId = philosopherId;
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
