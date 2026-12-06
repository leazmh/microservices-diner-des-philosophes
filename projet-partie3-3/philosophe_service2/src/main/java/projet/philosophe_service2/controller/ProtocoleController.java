package projet.philosophe_service2.controller;

import java.util.Map;

import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import projet.philosophe_service2.protocole.MessageDemande;
import projet.philosophe_service2.protocole.MessageFin;
import projet.philosophe_service2.protocole.MessageJeton;
import projet.philosophe_service2.protocole.ProtocoleJetons;

/** Les messages qu'un philosophe reçoit des AUTRES philosophes (plus de superviseur). */
@RestController
@RequestMapping("/protocole")
public class ProtocoleController {

	private final ProtocoleJetons protocole;

	public ProtocoleController(ProtocoleJetons protocole) {
		this.protocole = protocole;
	}

	@PostMapping("/demande")
	public String recevoirDemande(@RequestBody MessageDemande message) {
		protocole.recevoirDemande(message);
		return "OK";
	}

	@PostMapping("/fin")
	public String recevoirFin(@RequestBody MessageFin message) {
		protocole.recevoirFin(message);
		return "OK";
	}

	@PostMapping("/jeton")
	public String recevoirJeton(@RequestBody MessageJeton message) {
		protocole.recevoirJeton(message);
		return "OK";
	}

	@GetMapping("/etat")
	public Map<String, Object> etat() {
		return protocole.resume();
	}
}
