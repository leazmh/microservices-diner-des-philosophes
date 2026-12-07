package projet.superviseur_service.controller;

import projet.superviseur_service.philosophe.*;

import jakarta.annotation.PostConstruct;

import java.util.ArrayList;
import java.util.List;
import java.util.Random;
import org.springframework.beans.factory.annotation.*;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.client.*;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.kafka.annotation.KafkaListener;
import org.springframework.kafka.core.KafkaTemplate;

@RestController
@RequestMapping("/superviseur")
public class SuperviseurController {
	
	//Des listes qui regroupe tous les elements importants et que l'on va parcourir pour toruver ce que l'on cherche
	private List<PhilosopherEvent> listePhilosopher= new ArrayList<>();
	private List<Fourchette> listeFourchette= new ArrayList<>();
	private List<PhilosopherEating> listeEating= new ArrayList<>();
	
	private KafkaTemplate<String, Fourchette> kafkaTemplate;
	
	//Recevoir l'evenement depuis le micro service philosophe
	@KafkaListener(topics="${kafka.topic.philosopher-events:philosopher-events}",
			groupId="${spring.kafka.consumer.group-id:superviseur-group}")
	public void ecouterEvenement(PhilosopherEvent event) {
		System.out.println("[SUPERVISEUR] Reçu : id=" + (event != null ? event.getPhilosopherId() : null)
	            + ", event=" + (event != null ? event.getEvent() : null)
	            + ", clock=" + (event != null ? event.getLogicalClock() : null));
		if (event == null || event.getPhilosopherId() == null || event.getPhilosopherId() <= 0) {
		    return;
		}
		listePhilosopher.add(event);
		
		PhilosopherEating eating= creerTrouverPhilosophe(event.getPhilosopherId());
		String etat= event.getEvent();
		
		if ("HUNGRY".equalsIgnoreCase(etat)) {
			eating.setEvent(PhilosopherState.HUNGRY);
			eating.manger();
		}else if ("DONE".equalsIgnoreCase(etat)) {
			eating.repasTerminer();
		}
	}
	
	//Methodes qui vont créer les philosophes et les fouchettes, elles sont prives car uniquement dans le controller
	
	private Fourchette creerTrouverFourchette(int fourchetteId) {
		for(Fourchette f: listeFourchette) {
			if(f.getFourchetteId()== fourchetteId){
				return f;
			}
		}
		Fourchette nvFourchette = new Fourchette(fourchetteId, true, 0);
		listeFourchette.add(nvFourchette);
		return nvFourchette;
	}
	private PhilosopherEating creerTrouverPhilosophe(int philosopherId) {
		for( PhilosopherEating pe: listeEating) {
			if(pe.getPhilosopherId()== philosopherId) {
				return pe;
				}
		}
			Fourchette f1= creerTrouverFourchette(philosopherId);
			Fourchette f2= creerTrouverFourchette(philosopherId+1);// pour differer l'id des deux foruchettes sans pour autant demander aux client de donner a chaque fois les id
			PhilosopherEating nvPhilosophe= new PhilosopherEating(philosopherId, 0,f1,f2, PhilosopherState.THINKING);
			listeEating.add(nvPhilosophe);
			return nvPhilosophe;
		}
	
	
	@GetMapping("/philosopher/{id}/fourchette")
	public String demanderFourchette(@PathVariable int id) {
		PhilosopherEating p1= creerTrouverPhilosophe(id);
		boolean mange= p1.manger();
		return mange ? "Philosophe " +id + " mange." : "Philosophe " +id +" attend"; 
	}
	
	@GetMapping("/historique")
	public List<PhilosopherEvent> getHistorique(){
		return listePhilosopher;
	}
	
	@GetMapping("/fourchettes")
	public List<Fourchette> getFourchettes(){
		return listeFourchette;
	}
	
	
	

}
