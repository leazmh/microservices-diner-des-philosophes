package projet.philosophe_service2.controller;

import projet.philosophe_service2.philosophestate.*;
import jakarta.annotation.PostConstruct;
import java.util.Random;
import org.springframework.beans.factory.annotation.*;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.kafka.core.KafkaTemplate;
import org.springframework.web.client.RestTemplate;


@RestController
public class PhilosopherService2Controller {
	
	private int philosopherId;
	private String eventsTopic;
	private String superviseurUrl;
	
	private KafkaTemplate<String, PhilosopherEvent> kafkaTemplate;
	private Random random= new Random();
	private RestTemplate restTemplate= new RestTemplate();
	
	private PhilosopherState currentState= PhilosopherState.THINKING;
	private long logicalClock= 0;

	
	
	public PhilosopherService2Controller(KafkaTemplate<String, PhilosopherEvent> kafkaTemplate, 
			@Value("${philosopher.id}") int philosopherId,
			@Value("${kafka.topic.philosopher-events:philosopher-events}") String eventsTopic, 
			@Value("${superviseur.url:http://localhost:8086}") String superviseurUrl) {
		this.kafkaTemplate=kafkaTemplate;
		this.philosopherId=philosopherId;
		this.eventsTopic=eventsTopic;
		this.superviseurUrl=superviseurUrl;
	}
	
	@GetMapping("/status")
	public String getStattus() {
		return "Philosophe"+ philosopherId+ " | Etat:"+ currentState+ "| Heure: "+ logicalClock;	}


	
	@PostConstruct
	public void startCycle() {
					
		Thread thread = new Thread(()->  {
			while(true) {
				try {
					//Etat Penser, son etat initiale
					currentState =PhilosopherState.THINKING;
					Thread.sleep(1000+random.nextInt(2000)); // On cherche
					
					//Etat manger, l'un des trois etat qui interesse le moniteur
					currentState= PhilosopherState.HUNGRY;
					envoyerEvenement("HUNGRY");
					Thread.sleep(1000+random.nextInt(2000));
					while(!autorisationManger()) {
						Thread.sleep(1000+random.nextInt(2000));
					}
					currentState= PhilosopherState.EATING;
					envoyerEvenement("EATING");
					Thread.sleep(1000+ random.nextInt(2000));;
					
					//Fin du repas
					envoyerEvenement("DONE");
					//Le philosophe reprend la réflexion
					currentState=PhilosopherState.THINKING;
				}
				catch(InterruptedException e) {
					break;
				}
			}
		});
		thread.start();
	}
	
	//Methode pour savoir si le philosophe peut manger ou non
	private boolean autorisationManger() {
		try {
			String url=superviseurUrl+ "/superviseur/philosopher/"+ philosopherId+"/fourchette";
			String reponse= restTemplate.getForObject(url, String.class);
			return reponse !=null && reponse.contains("mange") && !reponse.contains("attend");
		}
		catch(Exception e) {
			return false;
		}
	}
	
	//Envoyer l'evenement vers le kafka
	public void envoyerEvenement(String EventName) {
		logicalClock++; //on incremente l'horloge pouir chaque changement d'evenement
		PhilosopherEvent event= new PhilosopherEvent(philosopherId, EventName,logicalClock);
		kafkaTemplate.send(eventsTopic,Integer.toString(philosopherId),event);
		}
}
