package projet.philosophe_service2.controller;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import org.springframework.web.context.WebApplicationContext;

@SpringBootTest(properties = {
        "philosopher.id=2",
        "philosophe.cycle.actif=false",
        "moniteur.kafka.actif=false",
        "protocole.traces=false"
})
class ProtocoleIntegrationTest {

    @Autowired
    private WebApplicationContext context;

    @Test
    void recevoirUneDemandePlusAncienne_donneLeJetonDeF2() throws Exception {
        MockMvc mockMvc = MockMvcBuilders.webAppContextSetup(context).build();

        mockMvc.perform(get("/protocole/etat"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.philosophe").value(2))
                .andExpect(jsonPath("$.jetonsDetenus[0]").value(2));

        mockMvc.perform(post("/protocole/demande")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"philosopherId\":1,\"horodatage\":1,\"horloge\":1}"))
                .andExpect(status().isOk())
                .andExpect(content().string("OK"));

        mockMvc.perform(get("/protocole/etat"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.jetonsDetenus").isEmpty())
                .andExpect(jsonPath("$.demandesRecues[0]").value("P1@1"));
    }
}
