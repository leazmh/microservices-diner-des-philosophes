package projet.superviseur_service;

import static org.junit.jupiter.api.Assertions.*;

import org.junit.jupiter.api.Test;

import projet.superviseur_service.controller.SuperviseurController;
import projet.superviseur_service.philosophe.Fourchette;
import projet.superviseur_service.philosophe.PhilosopherEating;
import projet.superviseur_service.philosophe.PhilosopherState;

class FaillesPartie2Test {

    @Test
    void faille_philosopheRefuseAlorsQuIlALesFourchettes() {
        Fourchette f1 = new Fourchette(1, true, 0);
        Fourchette f2 = new Fourchette(2, true, 0);
        PhilosopherEating p1 = new PhilosopherEating(1, 0, f1, f2, PhilosopherState.HUNGRY);

        assertTrue(p1.manger());
        assertFalse(p1.manger());
        assertEquals(1, f1.getPhilosopherId());
        assertEquals(1, f2.getPhilosopherId());
    }

    @Test
    void faille_rendLaFourchetteDuVoisin() {
        Fourchette f1 = new Fourchette(1, true, 0);
        Fourchette f2 = new Fourchette(2, false, 2);
        PhilosopherEating p1 = new PhilosopherEating(1, 0, f1, f2, PhilosopherState.HUNGRY);

        p1.repasTerminer();

        assertTrue(f2.isDisponible());
    }

    @Test
    void faille_deuxVoisinsPeuventMangerEnMemeTemps() throws InterruptedException {
        int conflits = 0;
        int erreurs = 0;

        for (int essai = 0; essai < 200; essai++) {
            SuperviseurController superviseur = new SuperviseurController();
            String[] reponses = new String[6];
            Thread[] threads = new Thread[6];

            for (int i = 1; i <= 5; i++) {
                int id = i;
                threads[i] = new Thread(() -> {
                    try {
                        reponses[id] = superviseur.demanderFourchette(id);
                    } catch (Exception e) {
                        reponses[id] = "erreur";
                    }
                });
            }
            for (int i = 1; i <= 5; i++) {
                threads[i].start();
            }
            for (int i = 1; i <= 5; i++) {
                threads[i].join();
            }

            for (int i = 1; i <= 5; i++) {
                if (reponses[i].equals("erreur")) {
                    erreurs++;
                }
            }
            for (int i = 1; i < 5; i++) {
                if (reponses[i].contains("mange") && reponses[i + 1].contains("mange")) {
                    conflits++;
                }
            }
        }

        System.out.println("Sur 200 essais : " + conflits + " fois deux voisins mangent ensemble, "
                + erreurs + " requetes en erreur");
    }
}
