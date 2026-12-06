# Parties 3.1 et 3.2 : section critique du superviseur

Ce dossier est une copie de la partie 2, modifiée. Les parties 3.1 et 3.2 partagent le même code.
Une seule propriété du superviseur permet de passer de l'une à l'autre :

```
superviseur.verrou=false   -> partie 3.1 (sans verrou)
superviseur.verrou=true    -> partie 3.2 (avec verrou)
```

## Ce qui a changé par rapport à la partie 2

### 1. Superviseur : une seule classe gère les fourchettes
Nouvelle classe `service/GestionnaireFourchettes.java`.
- **Table circulaire** : il y a `N` philosophes (`superviseur.nb-philosophes=5`) et `N` fourchettes.
  Le philosophe Pi utilise la fourchette Fi (gauche) et la fourchette F((i mod N) + 1) (droite).
  Ainsi P5 utilise F5 et F1, ce qui ferme bien la table. En partie 2, P5 prenait une fourchette F6
  que personne d'autre n'utilisait.
- **Demande en une seule fois, tout ou rien** : le superviseur vérifie Fi et Fi+1.
  Si les deux sont libres, il réserve les deux et répond `ACCORDE`. Sinon, il ne prend rien et répond `REFUSE`.
- **Section critique** : ce sont les méthodes `reserverLesDeux` (vérifier puis réserver)
  et `rendreLesDeux` (libérer).

### 2. Superviseur : les méthodes ne sont plus `synchronized`
En partie 2, toutes les méthodes du contrôleur étaient `synchronized`, donc un seul thread à la fois :
la course ne pouvait pas apparaître. Maintenant :
- **3.1, `verrou=false`** : plusieurs threads Tomcat exécutent la section critique en même temps.
  Une pause (`superviseur.pause-ms=50`) entre « vérifier » et « réserver » rend la course facile à voir.
  P1 et P2 voient tous les deux F2 libre, puis la prennent tous les deux : c'est un **conflit**.
- **3.2, `verrou=true`** : la section critique est entourée d'un `ReentrantLock`
  (`lock()` puis `unlock()` dans un `finally`). Un seul thread à la fois vérifie et réserve.
  Le verrou est créé en mode « équitable » (`new ReentrantLock(true)`) : les threads passent dans leur ordre d'arrivée.

Pour mesurer, le gestionnaire compte combien de philosophes croient tenir chaque fourchette.
Si ce nombre dépasse 1, il affiche `!!! CONFLIT` et incrémente un compteur. Ce compteur est un outil
de mesure : il ne fait pas partie de la solution.

### 3. Kafka ne sert plus qu'à l'historique
En partie 2, le superviseur réservait les fourchettes à la fois à la réception de `HUNGRY` (Kafka)
et lors de l'appel HTTP. Maintenant, les fourchettes se demandent **uniquement en HTTP**, comme dans le sujet.
Kafka continue d'alimenter l'historique et le moniteur.
La classe `PhilosopherEating` du superviseur a été supprimée : sa logique est passée dans le gestionnaire.

### 4. Nouveaux endpoints du superviseur (port 8086)
| Méthode | URL | Rôle |
|---|---|---|
| POST | `/superviseur/philosophers/{id}/fourchettes` | demander les 2 fourchettes, répond `ACCORDE` ou `REFUSE` |
| POST | `/superviseur/philosophers/{id}/liberer` | rendre les 2 fourchettes |
| GET | `/superviseur/etat` | verrou actif ?, nombre de conflits, état des fourchettes |
| GET | `/superviseur/fourchettes` | état des fourchettes |
| GET | `/superviseur/historique` | événements Kafka reçus |

Un id hors de 1..N renvoie une erreur 400.

### 5. Philosophe
- Il appelle `POST .../fourchettes` jusqu'à recevoir `ACCORDE`.
- Après avoir mangé, il appelle `POST .../liberer`, puis publie `DONE`.

Le moniteur n'a pas changé.

## Tester

### Test JUnit (sans Kafka ni Docker)
```
cd superviseur-service
./mvnw test          (Windows : mvnw.cmd test)
```
Le test `GestionnaireFourchettesTest` lance P1 et P2 exactement en même temps, 20 fois :
```
[TEST 3.1] sans verrou : 20/20 tours ou P1 ET P2 ont obtenu F2, conflits detectes = 20
[TEST 3.2] avec verrou : 0/20 tours avec double accord, conflits detectes = 0
```
Il vérifie aussi la table circulaire, les refus entre voisins, et 5 philosophes simultanés avec verrou
(au plus 2 mangent en même temps, jamais de conflit).

### Démonstration HTTP (superviseur seul)
```
cd superviseur-service
./mvnw spring-boot:run -Dspring-boot.run.arguments="--superviseur.verrou=false"
```
Puis, dans un autre terminal (Git Bash sous Windows) : `bash scripts/demo-concurrence.sh 10`.
On obtient `P1=ACCORDE P2=ACCORDE` et `conflits` > 0. On relance avec `--superviseur.verrou=true` :
un seul des deux obtient `ACCORDE` à chaque tour, et `conflits` vaut 0.

### Système complet
Même procédure qu'en partie 2 (Docker, moniteur, superviseur, puis les philosophes avec des ids de 1 à 5).
Il faut autant de philosophes que `superviseur.nb-philosophes`, ou changer cette valeur.
