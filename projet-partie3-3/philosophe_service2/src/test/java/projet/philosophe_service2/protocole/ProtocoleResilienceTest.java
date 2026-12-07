package projet.philosophe_service2.protocole;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;

class ProtocoleResilienceTest {

    private Expediteur expediteur = new Expediteur("[test]", 2, 50, 200);

    @AfterEach
    void arreter() {
        expediteur.arreter();
    }

    @Test
    void philosopheInjoignablePuisDeRetour_laDemandeEstRenvoyee() throws Exception {
        Transport transport = mock(Transport.class);
        doThrow(new RuntimeException("P2 injoignable"))
                .doNothing()
                .when(transport).envoyerDemande(eq(2), any(MessageDemande.class));
        ProtocoleJetons p1 = new ProtocoleJetons(1, 3, transport, expediteur, Observateur.AUCUN, false);

        p1.demanderFourchettes();

        verify(transport, timeout(2000).times(2)).envoyerDemande(eq(2), any(MessageDemande.class));
    }

    @Test
    void voisinEnPanne_lePhilosopheNePeutPasManger() throws Exception {
        Transport transport = mock(Transport.class);
        doThrow(new RuntimeException("P2 en panne"))
                .when(transport).envoyerDemande(eq(2), any(MessageDemande.class));
        ProtocoleJetons p1 = new ProtocoleJetons(1, 3, transport, expediteur, Observateur.AUCUN, false);

        p1.demanderFourchettes();
        boolean aMange = p1.attendreFourchettes(200, 1000);

        assertFalse(aMange);
        verify(transport, atLeast(3)).envoyerDemande(eq(2), any(MessageDemande.class));
    }
}
