package projet.philosophe_service2.protocole;

import java.time.Duration;
import java.util.List;

import org.springframework.http.client.SimpleClientHttpRequestFactory;
import org.springframework.web.client.RestTemplate;

/** Envoi des messages du protocole en HTTP (POST JSON), avec des délais d'attente courts. */
public class TransportHttp implements Transport {

	private final List<String> urls; // urls.get(i - 1) = adresse du philosophe Pi
	private final RestTemplate restTemplate;

	public TransportHttp(List<String> urls, long delaiConnexionMs, long delaiReponseMs) {
		this.urls = urls;
		SimpleClientHttpRequestFactory fabrique = new SimpleClientHttpRequestFactory();
		fabrique.setConnectTimeout(Duration.ofMillis(delaiConnexionMs));
		fabrique.setReadTimeout(Duration.ofMillis(delaiReponseMs));
		this.restTemplate = new RestTemplate(fabrique);
	}

	private String url(int philosopherId, String chemin) {
		return urls.get(philosopherId - 1) + "/protocole/" + chemin;
	}

	@Override
	public void envoyerDemande(int destinataire, MessageDemande message) {
		restTemplate.postForObject(url(destinataire, "demande"), message, String.class);
	}

	@Override
	public void envoyerFin(int destinataire, MessageFin message) {
		restTemplate.postForObject(url(destinataire, "fin"), message, String.class);
	}

	@Override
	public void envoyerJeton(int destinataire, MessageJeton message) {
		restTemplate.postForObject(url(destinataire, "jeton"), message, String.class);
	}
}
