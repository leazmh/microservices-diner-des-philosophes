package projet.philosophe_service2.protocole;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;

class ProtocoleJetonsMockitoTest {

    private Expediteur expediteur = new Expediteur("[test]", 2, 50, 200);

    @AfterEach
    void arreter() {
        expediteur.arreter();
    }

    @Test
    void demanderFourchettes_diffuseLaDemandeATousLesAutres() throws Exception {
        Transport transport = mock(Transport.class);
        ProtocoleJetons p1 = new ProtocoleJetons(1, 3, transport, expediteur, Observateur.AUCUN, false);

        p1.demanderFourchettes();

        verify(transport, timeout(1000)).envoyerDemande(eq(2), any(MessageDemande.class));
        verify(transport, timeout(1000)).envoyerDemande(eq(3), any(MessageDemande.class));
        verify(transport, never()).envoyerDemande(eq(1), any(MessageDemande.class));
    }

    @Test
    void recevoirDemandePlusAncienne_donneLeJeton() throws Exception {
        Transport transport = mock(Transport.class);
        ProtocoleJetons p2 = new ProtocoleJetons(2, 3, transport, expediteur, Observateur.AUCUN, false);

        p2.recevoirDemande(new MessageDemande(1, 1, 1));

        verify(transport, timeout(1000)).envoyerJeton(eq(1), any(MessageJeton.class));
        assertFalse(p2.getJetons().contains(2));
    }
}
