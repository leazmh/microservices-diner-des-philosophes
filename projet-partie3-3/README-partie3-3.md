# Partie 3.3 : protocole distribué par jetons (sans superviseur)

Ce dossier part de la partie 3.1/3.2. **Le superviseur a disparu** : les philosophes se coordonnent
entre eux, en HTTP. Kafka sert uniquement à alimenter le moniteur.

| Service | Port | Rôle |
|---|---|---|
| philosophe_service2 (x5) | 8081 à 8085 | P1 à P5 : cycle penser / faim / manger + protocole à jetons |
| monitor_service2 | **8080** (et non plus 8085, pris par P5) | historique et état, reçus par Kafka |

## 1. Le protocole

**Règle d'attribution** : Pi utilise Fi et F((i mod N) + 1). Chaque philosophe peut la calculer seul.
Au départ, Pi détient le **jeton** de Fi. Il existe un seul jeton par fourchette, et seul celui qui
détient les deux jetons de ses fourchettes peut manger.

**Messages HTTP** (contrôleur `ProtocoleController`) :
| Message | Envoyé à | Signification |
|---|---|---|
| `POST /protocole/demande` `{philosopherId, horodatage, horloge}` | tous les autres | « j'ai faim depuis l'instant `horodatage` » |
| `POST /protocole/jeton` `{fourchetteId, version, emetteurId, horloge}` | un philosophe | « je te donne le jeton de cette fourchette » |
| `POST /protocole/fin` `{philosopherId, horodatage, horloge}` | tous les autres | « j'ai mangé, oubliez ma demande » |
| `GET /protocole/etat` | (navigateur) | jetons détenus, demandes connues, horloge, nombre de repas, attentes |

**Horloge de Lamport** : +1 à chaque événement local ou envoi, et `max(locale, reçue) + 1` à chaque réception.
Les demandes sont classées par (horodatage, id). Tous les philosophes les classent donc dans le même ordre,
et deux demandes « simultanées » (même horodatage) sont départagées par l'id.

**Règle des jetons** (méthode `reevaluer()` de `ProtocoleJetons`), appliquée après chaque message reçu :
> Si je détiens un jeton et que **je ne mange pas**, je le donne à la **demande la plus ancienne**
> qui a besoin de cette fourchette, même si j'ai faim moi-même et que ma demande est plus récente.
> Si la plus ancienne est la mienne, ou si personne n'en a besoin, je le garde.
> Quand j'ai faim et que j'ai mes deux jetons, je mange. Pendant le repas, je ne cède rien.

## 2. Pourquoi c'est correct

- **Exclusivité** : il y a un seul jeton par fourchette. Le jeton est retiré de mon état *avant* d'être envoyé,
  et un jeton reçu deux fois (même `version`) est ignoré. Une même fourchette ne peut donc jamais servir
  à deux philosophes en même temps.
- **Pas d'interblocage** : l'interblocage classique (chacun garde une fourchette et attend l'autre) est
  impossible, car la demande la plus ancienne n'a jamais à céder un jeton : personne n'est prioritaire sur elle.
  Elle réunit donc ses deux jetons et mange.
- **Pas de famine, et équité** : une demande ne peut que vieillir. Après avoir reçu ma demande, un autre philosophe
  ne peut plus créer de demande plus ancienne que la mienne (son horloge est passée au-dessus).
  Chacun peut donc me doubler au plus une fois, puis ma demande devient la plus ancienne. C'est l'ordre
  « premier arrivé, premier servi » au sens de Lamport.
- **Concurrence** : chaque philosophe reçoit des messages sur plusieurs threads HTTP en même temps, en plus de
  son propre cycle. Son état local est protégé par un `ReentrantLock`. Les envois partent en arrière-plan,
  jamais en gardant le verrou pendant un appel réseau, ce qui évite qu'un appel réseau bloque tout.

## 3. Délais, pertes et renvois

- Chaque appel HTTP a un délai d'attente (connexion 1 s, réponse 2 s).
- Un envoi qui échoue est **réessayé**, après 200 ms, 400 ms, 800 ms... jusqu'à 5 s maximum (`Expediteur`),
  sans jamais abandonner, car un jeton perdu bloquerait sa fourchette.
- Un message peut arriver deux fois (il est arrivé, mais la réponse s'est perdue). Les demandes sont donc
  mémorisées par philosophe (une seule par philosophe), les fins sont idempotentes, et les jetons portent un
  numéro de version.
- Si un philosophe attend ses jetons plus de 5 s, il **rediffuse sa demande** avec le même horodatage,
  donc sans perdre sa priorité.
- Une demande qui arrive après sa propre fin (messages dans le désordre) est ignorée.
- Un philosophe qui reçoit un jeton sans l'avoir demandé renvoie sa FIN à l'émetteur, qui n'avait
  sans doute pas reçu la première.

**Limite connue** (à discuter dans le rapport, puis en partie 4 et en 3.4) : si un philosophe **s'arrête**,
les jetons qu'il détient sont perdus et ses voisins attendent indéfiniment. S'il redémarre, il recrée le jeton
de sa fourchette, ce qui peut produire un second jeton. Le protocole tolère les pertes de *messages*,
pas les pannes de *philosophes*. ZooKeeper (partie 3.4) apporte justement cette gestion des pannes
(sessions et nœuds éphémères).

## 4. Fichiers modifiés ou ajoutés (philosophe_service2)

- `protocole/ProtocoleJetons.java` : **le cœur** (état, règle des jetons, horloge de Lamport, traces)
- `protocole/Demande.java` : demande horodatée et son ordre total
- `protocole/MessageDemande|MessageJeton|MessageFin.java` : les messages HTTP
- `protocole/Expediteur.java` : envois en arrière-plan, avec renvois et attente croissante
- `protocole/TransportHttp.java` : envoi HTTP (RestTemplate avec délais d'attente)
- `protocole/ObservateurKafka.java` : publie HUNGRY / EATING / DONE vers le moniteur
- `protocole/ProtocoleConfig.java` : lit `application.properties` et assemble le tout
- `controller/ProtocoleController.java` : réception des messages
- `controller/PhilosopherService2Controller.java` : le cycle penser / faim / manger
- Supprimés : `Fourchette` et `PhilosopherEating`, qui ne servaient plus. Le superviseur est supprimé lui aussi.

## 5. Lancer

Sur Mac ou Linux, si `./mvnw` répond « Permission denied », lance une fois `chmod +x */mvnw`.

1. *(facultatif, pour le moniteur)* `docker compose up -d`, puis le moniteur :
   `cd monitor_service2` puis `mvnw.cmd spring-boot:run` (Windows) ou `./mvnw spring-boot:run`.
   Sans Kafka, les philosophes fonctionnent quand même : ils affichent simplement `[KAFKA] evenement non publie`.
   On peut aussi ajouter `--moniteur.kafka.actif=false`.
2. Les 5 philosophes, depuis le dossier `projet-partie3-3` :
   - Windows : `scripts\lancer-philosophes.bat` (une fenêtre par philosophe)
   - Mac / Linux / Git Bash : `bash scripts/lancer-philosophes.sh` (traces dans `logs/p1.log`...),
     puis `bash scripts/arreter-philosophes.sh` pour arrêter
   - à la main : `java -jar target/philosophe_service2-0.0.1-SNAPSHOT.jar --philosopher.id=3 --server.port=8083`
3. Observer :
   - http://localhost:8081/protocole/etat ... http://localhost:8085/protocole/etat
   - http://localhost:8081/status
   - http://localhost:8080/monitor/philosophers/1/historique (si Kafka et le moniteur tournent)

**Les 5 philosophes doivent tous être lancés** : la liste `philosophes.urls` en contient 5.
Pour en avoir plus ou moins, modifie cette liste.

## 6. Lire les traces

```
[P2] h=3  DONNE jeton F2 (v1) a P1 (demande plus ancienne)
[P1] h=5  MANGE avec F1 + F2 (demande P1@1, attente 719 ms)
[P2] h=12 RECOIT jeton F3 (v1) de P3
[P2] h=19 DONNE jeton F3 (v2) a P3 (demande plus ancienne)
```
`h` est l'horloge de Lamport du philosophe, et `P1@1` désigne la demande de P1 horodatée 1.
On doit voir deux voisins ne jamais `MANGE` en même temps, alors que deux non-voisins (P1 et P3 par exemple) le peuvent.

## 7. Tests (`ProtocoleJetonsTest`, sans Kafka ni réseau réel)

```
cd philosophe_service2
mvnw.cmd test     (ou ./mvnw test)
```
Les N philosophes tournent dans le même programme, avec un réseau simulé (délais aléatoires, pertes, doublons).
Un contrôleur global vérifie qu'aucune fourchette n'est utilisée par deux philosophes à la fois.
Exemple de résultats :
```
[TEST 3.3 reseau fiable] 5 philosophes x 50 repas, violations=0
[TEST 3.3 15% pertes + 10% doublons] 5 philosophes x 30 repas, violations=0, messages perdus=265, doublons=187
[TEST 3.3 8 philosophes] 8 philosophes x 30 repas, violations=0
[TEST 3.3 equite] repas en 3 s : P1=105 P2=105 P3=105 P4=105 P5=105
```
Les tests vérifient aussi l'ordre total des demandes, l'horloge de Lamport, le rejet des jetons en double,
le cas de deux demandes simultanées, et qu'à la fin il reste **exactement un jeton par fourchette**.

**Remarque pour l'analyse** : l'ordre strict « premier arrivé, premier servi » garantit l'équité, mais il réduit
le parallélisme. Un philosophe qui attend peut garder un jeton dont un voisin plus récent aurait besoin.
Quand tout le monde redemande sans pause, on observe souvent un seul mangeur à la fois. Avec des temps
de réflexion réalistes, deux non-voisins mangent bien ensemble (vu dans l'essai réel : P1 et P4).
C'est le compromis entre équité et débit à discuter dans le rapport.
