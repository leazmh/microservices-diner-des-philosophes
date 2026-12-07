# Partie 4 : tests unitaires et tests d'intégration

## Où sont les tests

| Exigence | Classe de test | Projet |
|---|---|---|
| Unitaires (JUnit 5) | `ProtocoleJetonsTest` : ordre total des demandes, horloge de Lamport, règle d'attribution circulaire, jeton reçu deux fois ignoré, deux demandes simultanées | `projet-partie3-3/philosophe_service2` |
| Unitaires (JUnit 5 + Mockito) | `ProtocoleJetonsMockitoTest` : le `Transport` est remplacé par un mock. On vérifie que la demande est diffusée à tous les autres philosophes, et qu'un jeton est donné à une demande plus ancienne | `projet-partie3-3/philosophe_service2` |
| Intégration (Spring Boot) | `ProtocoleIntegrationTest` : `@SpringBootTest` + MockMvc. Le philosophe P2 démarre avec Spring, reçoit en HTTP la demande de P1 sur `/protocole/demande`, et cède son jeton F2 (vérifié sur `/protocole/etat`) | `projet-partie3-3/philosophe_service2` |
| Concurrence | `ProtocoleJetonsTest` : 5 puis 8 philosophes qui demandent à manger en même temps, contrôle qu'aucune fourchette n'est utilisée par deux philosophes | `projet-partie3-3/philosophe_service2` |
| Concurrence (3.1 / 3.2) | `GestionnaireFourchettesTest` : P1 et P2 demandent F2 en même temps, sans verrou puis avec verrou | `projet-partie3-1-2/superviseur-service` |
| Résilience | `ProtocoleJetonsTest` : réseau simulé avec 15 % de pertes et 10 % de doublons | `projet-partie3-3/philosophe_service2` |
| Résilience (Mockito) | `ProtocoleResilienceTest` : un voisin injoignable puis de retour (la demande est renvoyée), et un voisin en panne définitive (le philosophe ne peut pas manger) | `projet-partie3-3/philosophe_service2` |

## Lancer les tests

Dans Eclipse : clic droit sur une classe de test, puis **Run As > JUnit Test**.

En ligne de commande :
```
cd projet-partie3-3/philosophe_service2
mvnw.cmd test        (Mac / Linux : ./mvnw test)
```
Aucun test n'a besoin de Kafka ni de Docker. Pendant `ProtocoleIntegrationTest`, les lignes « echec envoi » sont normales :
P2 essaie d'envoyer le jeton à P1, qui n'est pas lancé.

## Résultats

- 3.1 sans verrou : 20 tours sur 20 où P1 et P2 obtiennent tous les deux F2. 3.2 avec verrou : 0 sur 20.
- 3.3, réseau fiable, 5 philosophes x 50 repas : 0 violation.
- 3.3, 15 % de pertes et 10 % de doublons : 0 violation.
- 3.3, 8 philosophes : 0 violation.
- Équité : les 5 philosophes mangent le même nombre de fois.
- Un voisin en panne définitive : le philosophe qui attend son jeton ne mange jamais.

## Analyse

**Ce que les tests vérifient.** Sur toutes les exécutions testées, une fourchette n'est jamais utilisée
par deux philosophes en même temps, avec 5 ou 8 philosophes, et même quand le réseau perd ou duplique
des messages. Les demandes sont classées par horloge de Lamport puis par identifiant, et les philosophes
mangent autant de fois les uns que les autres. Sans verrou (3.1) les tests montrent des conflits,
avec verrou (3.2) il n'y en a plus.

**Ce qu'ils ne prouvent pas.** Un test ne couvre que les exécutions qu'il a produites : il montre la présence
d'erreurs, jamais leur absence. Pour garantir l'absence d'interblocage et de famine dans toutes les exécutions
possibles, il faudrait une vérification formelle (par exemple un model checker, ou la preuve de l'invariant
« un seul jeton par fourchette »).

**Limites.** Le protocole tolère la perte de messages, mais pas la panne d'un philosophe : un voisin en panne
bloque définitivement celui qui attend son jeton. C'est ce que la partie 3.4 (ZooKeeper) doit résoudre.
L'ordre « premier arrivé, premier servi » garantit l'équité, mais il réduit le nombre de philosophes
qui mangent en même temps.
