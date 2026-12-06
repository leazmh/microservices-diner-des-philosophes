package projet.monitor_service1.controller;

import jakarta.annotation.PostConstruct;
import org.springframework.beans.factory.annotation.*;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.client.*;
import org.springframework.beans.factory.annotation.Value;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.CopyOnWriteArrayList;
import org.springframework.kafka.annotation.KafkaListener;
@RestController
@RequestMapping("/monitor")
public class MonitorService1Controller {
	
	private List<PhilosopherEvent> historique = new ArrayList<>();
	
	@KafkaListener(
			topics="${kafka.topic.philospher-events:philosopher-events}",
			groupId= "${spring.kafka.consumer.group-id:monitor-group}")

	public void recevoirEvent(PhilosopherEvent event) {
		historique.add(event);
	}
	
	@GetMapping("/philosophers/{id}/historique")
	public List<PhilosopherEvent> getHistorique(@PathVariable int id) {
		List<PhilosopherEvent> resultat= new ArrayList<>();
		for (PhilosopherEvent e: historique){
			if (e.getPhilospherId() ==id) {
				resultat.add(e);
			}
		}
		return resultat;
	}
	
	@GetMapping("/philosophers/{id}/state")
    public String getState(@PathVariable int id) {
        PhilosopherEvent lastEvent = null;

        for (PhilosopherEvent e : historique) {
            if (e.getPhilospherId()==id ) {
                if (lastEvent == null || e.getLogicalClock() > lastEvent.getLogicalClock()) {
                    lastEvent = e;
                }
            }
        }

        if (lastEvent == null) {
            return "UNKNOWN";
        }
        if ("DONE".equals(lastEvent.getEvent())) {
            return "THINKING";
        }
        return lastEvent.getEvent();
    }
}
