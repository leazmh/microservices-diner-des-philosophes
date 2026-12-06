package projet.philosophe_service2;

import org.junit.jupiter.api.Test;
import org.springframework.boot.test.context.SpringBootTest;

@SpringBootTest(properties = { "philosophe.cycle.actif=false", "moniteur.kafka.actif=false" })
class PhilosopheService2ApplicationTests {

	@Test
	void contextLoads() {
	}

}
