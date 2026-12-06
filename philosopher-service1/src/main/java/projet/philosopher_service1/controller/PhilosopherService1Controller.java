package projet.philosopher_service1.controller;

import projet.philosopher_service1.estate.*;
import jakarta.annotation.PostConstruct;
import java.util.Random;
import org.springframework.beans.factory.annotation.*;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.client.*;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.kafka.core.KafkaTemplate;

@RestController
public class PhilosopherService1Controller {
	
	@Value("${philosopher.id}")
	private int philosopherId;
	
	
	private KafkaTemplate<String, PhilosopherEvent> kafkaTemplate;
	private Random random= new Random();
	
	private PhilosopherState currentState= PhilosopherState.THINKING;
	private long logicalClock= 0;

	@Value("${kafka.topic.philosopher-events:philosopher-events}") 
	private String eventsTopic;
	
	public PhilosopherService1Controller(KafkaTemplate<String, PhilosopherEvent> kafkaTemplate, 
			@Value("${philosopher.id}") int philosopherId,
			@Value("${kafka.topic.philosopher-events:philosopher-events}") String eventsTopic ) {
		this.kafkaTemplate=kafkaTemplate;
		this.philosopherId=philosopherId;
		this.eventsTopic=eventsTopic;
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
	
	
	//Envoyer l'evenement vers le kafka
	public void envoyerEvenement(String EventName) {
		logicalClock++; //on incremente l'horloge pouir chaque changement d'evenement
		PhilosopherEvent event= new PhilosopherEvent(philosopherId, EventName,logicalClock);
		kafkaTemplate.send(eventsTopic,Integer.toString(philosopherId),event);
		}
	
}
