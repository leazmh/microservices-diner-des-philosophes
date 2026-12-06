package projet.superviseur_service.controller;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.CopyOnWriteArrayList;

import org.springframework.http.HttpStatus;
import org.springframework.kafka.annotation.KafkaListener;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

import projet.superviseur_service.philosophe.Fourchette;
import projet.superviseur_service.philosophe.PhilosopherEvent;
import projet.superviseur_service.service.GestionnaireFourchettes;

@RestController
@RequestMapping("/superviseur")
public class SuperviseurController {

	private final GestionnaireFourchettes gestionnaire;

	// historique des événements Kafka (liste sûre pour plusieurs threads)
	private final List<PhilosopherEvent> listePhilosopher = new CopyOnWriteArrayList<>();

	public SuperviseurController(GestionnaireFourchettes gestionnaire) {
		this.gestionnaire = gestionnaire;
	}

	// Kafka ne sert plus qu'à garder l'historique : les fourchettes se demandent maintenant en HTTP.
	@KafkaListener(topics = "${kafka.topic.philosopher-events:philosopher-events}",
			groupId = "${spring.kafka.consumer.group-id:superviseur-group}")
	public void ecouterEvenement(PhilosopherEvent event) {
		if (event == null || event.getPhilosopherId() == null || event.getPhilosopherId() <= 0) {
			return;
		}
		listePhilosopher.add(event);
	}

	// IMPORTANT : ces méthodes ne sont PAS "synchronized".
	// Tomcat traite chaque requête dans un thread différent : c'est le gestionnaire
	// qui décide s'il protège (3.2) ou non (3.1) la section critique.

	@PostMapping("/philosophers/{id}/fourchettes")
	public String demanderFourchettes(@PathVariable int id) {
		return gestionnaire.demanderFourchettes(id) ? "ACCORDE" : "REFUSE";
	}

	@PostMapping("/philosophers/{id}/liberer")
	public String libererFourchettes(@PathVariable int id) {
		gestionnaire.libererFourchettes(id);
		return "LIBERE";
	}

	@GetMapping("/fourchettes")
	public List<Fourchette> getFourchettes() {
		return gestionnaire.getFourchettes();
	}

	@GetMapping("/etat")
	public Map<String, Object> getEtat() {
		Map<String, Object> etat = new LinkedHashMap<>();
		etat.put("verrou", gestionnaire.isVerrouActif());
		etat.put("nbPhilosophes", gestionnaire.getNbPhilosophes());
		etat.put("conflits", gestionnaire.getConflits());
		etat.put("fourchettes", gestionnaire.getFourchettes());
		return etat;
	}

	@GetMapping("/historique")
	public List<PhilosopherEvent> getHistorique() {
		return List.copyOf(listePhilosopher);
	}

	// id de philosophe hors de 1..N -> réponse 400 au lieu d'une erreur 500
	@ExceptionHandler(IllegalArgumentException.class)
	@ResponseStatus(HttpStatus.BAD_REQUEST)
	public String idInvalide(IllegalArgumentException e) {
		return e.getMessage();
	}
}
