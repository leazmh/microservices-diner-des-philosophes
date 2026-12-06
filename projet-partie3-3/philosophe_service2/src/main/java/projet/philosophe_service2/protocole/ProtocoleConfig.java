package projet.philosophe_service2.protocole;

import java.util.List;

import org.springframework.beans.factory.ObjectProvider;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.kafka.core.KafkaTemplate;

import projet.philosophe_service2.philosophestate.PhilosopherEvent;

/** Assemble le protocole à partir de application.properties. */
@Configuration
public class ProtocoleConfig {

	@Bean(destroyMethod = "arreter")
	public Expediteur expediteur(@Value("${philosopher.id}") int id,
			@Value("${protocole.renvoi-initial-ms:200}") long delaiInitial,
			@Value("${protocole.renvoi-max-ms:5000}") long delaiMax) {
		return new Expediteur("[P" + id + "]", 4, delaiInitial, delaiMax);
	}

	@Bean
	public ProtocoleJetons protocoleJetons(@Value("${philosopher.id}") int id,
			@Value("${philosophes.urls}") List<String> urls,
			@Value("${protocole.http.delai-connexion-ms:1000}") long delaiConnexion,
			@Value("${protocole.http.delai-reponse-ms:2000}") long delaiReponse,
			@Value("${moniteur.kafka.actif:true}") boolean kafkaActif,
			@Value("${kafka.topic.philosopher-events:philosopher-events}") String topic,
			@Value("${protocole.traces:true}") boolean traces,
			ObjectProvider<KafkaTemplate<String, PhilosopherEvent>> kafka,
			Expediteur expediteur) {
		Observateur observateur = kafkaActif ? new ObservateurKafka(kafka.getObject(), topic) : Observateur.AUCUN;
		Transport transport = new TransportHttp(urls, delaiConnexion, delaiReponse);
		System.out.println("[P" + id + "] demarrage : " + urls.size() + " philosophes, fourchettes F"
				+ ProtocoleJetons.fourchetteGauche(id) + " et F" + ProtocoleJetons.fourchetteDroite(id, urls.size()));
		return new ProtocoleJetons(id, urls.size(), transport, expediteur, observateur, traces);
	}
}
