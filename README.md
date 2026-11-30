# BiblioTech : TP 03, Backend REST sécurisé, testé et industrialisable

BiblioTech devient une API REST en JSON, sans servlets ni JSP. Elle est sécurisée par JAAS
(token Bearer), testée à trois niveaux, et prête pour la production : logs JSON, test de
charge, documentation OpenAPI.

## Architecture

```
Client (curl, k6, REST-Assured)
   │  HTTP + JSON, Authorization: Bearer <token>
   ▼
JournalRequetesFilter   → requestId + une ligne de log par requête
JaasAuthFilter          → JAAS : token valide ? sinon 401
@RolesAllowed           → bon rôle ? sinon 403
Ressources JAX-RS       → DTO, @Valid, codes HTTP          (com.bibliotech.api)
Services                → règles métier, transactions        (com.bibliotech.service)
Repositories            → requêtes JPA                       (com.bibliotech.repository)
Hibernate / PostgreSQL  (H2 en mémoire pour les tests)
```

Les erreurs de toutes les couches sont transformées en JSON par deux `ExceptionMapper`.

## Lancer le projet

1. Créer la base : exécuter `sql/schema.sql` dans PostgreSQL (base `bibliotech`, rôle `bibliotech_app`).
2. `mvn clean package` : construit le WAR et lance les tests rapides (Surefire).
3. Déployer `target/bibliotech.war` sur Tomcat 10.1 (port 8081 chez moi).
4. Tester : `curl http://localhost:8081/bibliotech/api/health`, puis les requêtes de `bibliotech.http`.
5. `mvn clean verify` : ajoute les tests d'API de bout en bout (Failsafe).

## Partie I - Exposition REST (fondation)

## Exercice 1 : mise en place de JAX-RS

**Pourquoi Jersey ?** C'est l'implémentation de référence de JAX-RS, bien documentée, et elle
s'installe dans Tomcat avec trois dépendances. RESTEasy est surtout pratique sur WildFly, où il
est déjà intégré. Comme BiblioTech tourne sur Tomcat depuis le début, Jersey était le choix logique.

**Pourquoi cette configuration ?** Une seule classe `JerseyConfig` (`@ApplicationPath("/api")`)
remplace toute configuration dans `web.xml`. Jersey y trouve tout seul les ressources du package
`com.bibliotech.api`, et toute l'API est rangée sous `/api`.

### Q1.1 : Comment Tomcat trouve `JerseyConfig` ?
Au démarrage, Tomcat lance les « initialiseurs » présents dans les jars. `jersey-container-servlet`
en fournit un, qui récupère toutes les classes héritant de `Application`, dont `JerseyConfig`.
Il crée alors une servlet Jersey sur `/api/*`.
Sans `@ApplicationPath`, Jersey ne sait pas sur quelle URL se placer : aucune servlet n'est créée
et toute l'API répond 404.

### Q1.2 : Pourquoi `jersey-hk2` ?
Jersey a besoin d'un moteur d'injection pour créer ses objets et remplir les `@Inject` et
`@Context`. Ce moteur n'est plus inclus dans Jersey : `jersey-hk2` le fournit.
Avec Quarkus, c'est ArC (son CDI) qui s'en charge ; avec Spring Boot, c'est le conteneur Spring.

**Résultat des tests :**

![Tests des endpoints JAX-RS avec curl](docs/captures-tp3/01-jaxrs-endpoints-test.jpeg)

Les quatre appels répondent en JSON : `/helloWorld`, `/params/query` avec et sans `?q=`
(le cas sans paramètre renvoie bien `null` au lieu de planter), et `/params/path/42`.

## Exercice 2 : API REST Livres et Emprunts

Les servlets et les JSP ont disparu : l'application ne parle plus qu'en JSON, sous `/api`.
Les ressources REST ne font que trois choses : lire la requête, appeler un service du TP 2,
choisir le bon code HTTP.

### Q2.1 : Pourquoi des DTO plutôt que les entités ?
1. **Sécurité** : on choisit exactement ce qui sort. Demain, une entité `Utilisateur` avec un
   mot de passe ne risquera pas de partir dans le JSON par erreur.
2. **Lazy loading** : une entité contient des relations LAZY. En la transformant en JSON après
   la fermeture de la base, on tombe sur une `LazyInitializationException` (ou sur la boucle
   infinie Livre → emprunts → livre vue au TP 2).
3. **Couplage** : si je renomme une colonne, le JSON ne change pas. Le contrat de l'API reste
   stable même quand la base évolue.

### Q2.2 : PUT ou PATCH, lequel est idempotent ?
PUT. Envoyer deux fois « le livre devient exactement ceci » donne le même résultat qu'une fois.
PATCH ne l'est pas forcément : « ajoute 1 exemplaire » envoyé deux fois en ajoute 2.
Conséquence : un proxy peut rejouer un PUT sans risque après un timeout. Avec un PATCH, il
risque d'appliquer la modification deux fois.

### Q2.3 : Pourquoi 201 + Location après un POST ?
201 dit clairement « une nouvelle ressource a été créée », et `Location` donne son adresse.
Le client n'a pas à deviner l'URL ni à la reconstruire à partir de l'id.
En répondant toujours 200, on perd cette information : le client ne sait plus distinguer une
création d'une simple modification, et les outils qui s'appuient sur la norme HTTP non plus.

### Pattern Builder (2.6)
J'ai ajouté `Livre.builder()...build()`.
- **Avantages** : le code se lit comme une phrase (`.titre("...").auteur("...")`), on ne mélange
  plus les `int` d'un constructeur à 5 paramètres, et les champs facultatifs ont une valeur
  par défaut (les disponibles égalent le total).
- **Limites** : c'est beaucoup de code à écrire pour chaque classe, et il faut le maintenir à
  chaque nouveau champ. Avec Spring, MapStruct génère ce mapping automatiquement ; un record
  DTO avec une méthode `versEntite()` suffit souvent.

**Résultat des tests :**

![Tests de l'API des livres](docs/captures-tp3/02-api-livres.jpeg)

Le catalogue est paginé (`?page=0&size=2` renvoie 2 livres), la création répond **201** avec
un header `Location` qui pointe vers le nouveau livre, et le PUT répond **200**.

![Tests de l'API des emprunts](docs/captures-tp3/03-api-emprunts.jpeg)

L'emprunt répond **201** avec son `Location`, la liste affiche le statut calculé (`EN_RETARD`
quand la date est dépassée), le retour répond **200** et la suppression d'un livre **204**.

## Partie II - Validation, erreurs et robustesse

## Exercices 3 et 4 : validation et gestion des erreurs

Toutes les erreurs répondent maintenant en JSON, avec le bon code HTTP :

| Code | Quand |
|---|---|
| 400 | DTO invalide, JSON mal formé, corps absent |
| 404 | livre, étudiant ou emprunt inexistant |
| 409 | livre indisponible, emprunt déjà rendu, livre qui a des emprunts |
| 500 | bug imprévu (trace dans les logs, rien d'exposé au client) |

Deux mappers suffisent : un pour Bean Validation (`ConstraintViolationMapper`), et un seul
pour tout le reste (`ApiExceptionMapper`). Il choisit le code avec un `switch` sur le type
d'exception : la règle se lit en un coup d'œil, et rien ne passe à travers grâce au `default`.

**Douleur volontaire :** avant ces mappers, une `NullPointerException` dans `EmpruntService`
renvoyait une page HTML de Tomcat avec toute la stack trace. Un client ne peut rien en faire,
et un attaquant y lit l'organisation interne du code.

![NullPointerException sans gestion des erreurs](docs/captures-tp3/04-npe-sans-gestion-erreurs.jpeg)

**Après :**

![500 propre en JSON](docs/captures-tp3/04b-npe-avec-gestion-erreurs.jpeg)

![Erreurs 400, 404 et 409 en JSON](docs/captures-tp3/05-erreurs-400-404-409.jpeg)

Toutes les requêtes de test (un exemple par code) sont dans `bibliotech.http`.

### Q3.1 : Bean Validation peut-elle vérifier qu'un `livreId` existe ?
Non. Bean Validation regarde seulement la forme de la donnée (pas nulle, positive...). Elle n'a
pas accès à la base. La vérification se fait dans le **service** : c'est lui qui lit le livre
dans la transaction, et il sait de toute façon s'il l'a trouvé. La faire dans la ressource
obligerait à dupliquer la logique et à interroger la base une fois de plus. La mettre dans le
repository y ajouterait une règle métier, alors qu'il ne doit faire que des requêtes.

### Q4.1 : 401 ou 403 ?
- **401 Unauthorized** : « je ne sais pas qui tu es ». Le token est absent, faux ou expiré.
  Exemple : appeler `GET /api/livres` sans header `Authorization`.
  Le client doit **se reconnecter** (retour à l'écran de login), puis réessayer.
- **403 Forbidden** : « je sais qui tu es, mais tu n'as pas le droit ». Exemple : Alice,
  connectée en USER, essaie de créer un livre.
  Le client doit **abandonner** : se reconnecter ou réessayer ne changera rien.

## Partie III - Sécurité (authentification stateless avec JAAS)

## Exercice 5.1 : le modèle Utilisateur

J'ai ajouté une entité `Utilisateur` (tables `utilisateur` et `utilisateur_role`), séparée
d'`Etudiant` :
- **`Etudiant`**, c'est la personne qui emprunte des livres (le métier) ;
- **`Utilisateur`**, c'est le compte qui se connecte : login, mot de passe, rôles (la sécurité).

**Pourquoi les séparer ?**
- Tout le monde n'est pas étudiant : un bibliothécaire a un compte ADMIN sans être étudiant
  (`etudiant_id` vide).
- Chaque entité garde un seul rôle. On peut changer la façon de se connecter (autre mot de
  passe, compte désactivé, plus tard une connexion via l'université) sans toucher aux
  emprunts ni aux données de l'étudiant.
- Les informations sensibles (empreinte du mot de passe) restent à part : on ne risque pas
  de les renvoyer par erreur avec les données d'un étudiant.

**Mots de passe :** jamais stockés en clair, seulement leur empreinte **BCrypt** (coût 12).
On ne peut pas retrouver le mot de passe à partir de l'empreinte, et un sel aléatoire rend
chaque empreinte unique, même pour deux mots de passe identiques.

Comptes de démo (mot de passe `secret`) :

| Login | Rôles | Étudiant |
|---|---|---|
| `admin` | ADMIN, USER | aucun (bibliothécaire) |
| `alice` | USER | Alice Martin (ET123456) |
| `bob` | USER | Bob Durand (ET234567) |

![Empreintes BCrypt générées](docs/captures-tp3/08-empreintes-bcrypt.jpeg)
![Table utilisateur dans PostgreSQL](docs/captures-tp3/09-table-utilisateur.jpeg)

## Exercice 5 : authentification avec JAAS

**Le flux de connexion :**
1. Le client envoie `POST /api/login` avec son login et son mot de passe.
2. `AuthResource` lance JAAS (`LoginContext("BiblioTechLogin")`), qui appelle `DbLoginModule`.
3. `DbLoginModule` cherche le compte en base et compare le mot de passe à son empreinte BCrypt.
4. Si c'est bon, JAAS remplit un `Subject` avec un `UserPrincipal` (qui il est) et des
   `RolePrincipal` (ses rôles).
5. L'API émet un token (32 octets aléatoires, valable 1 heure) et le renvoie au client.
6. Le client renvoie ce token à chaque requête : le serveur ne garde aucune session HTTP.

`jaas.conf` est chargé au démarrage par `JaasInitializer`, qui l'écrit dans les logs :

![JAAS chargé au démarrage](docs/captures-tp3/10-jaas-charge-au-demarrage.jpeg)
![Connexion réussie et refusée](docs/captures-tp3/11-login-200-401.jpeg)

**Deux protections en plus :**
- Login inconnu ou mauvais mot de passe : toujours le **même message** (401). Un attaquant
  ne peut pas savoir quels comptes existent.
- Si le login est inconnu, on fait quand même un calcul BCrypt sur une empreinte factice :
  la réponse prend le **même temps**, et le chronomètre ne trahit rien non plus.

### Q5.1 : Un TokenStore en mémoire, est-ce encore stateless ?
Pas vraiment. Le client, lui, est stateless : il renvoie son token à chaque fois, sans
cookie de session. Mais le serveur garde un état : la table des tokens.
1. **Plusieurs Tomcat derrière un load-balancer** : un token créé sur le serveur A est
   inconnu de B et C. Il faudrait des « sticky sessions », ou un stockage partagé (Redis, base).
2. **Révocation** : c'est le gros avantage. Pour bloquer un token volé, il suffit de le
   supprimer de la table. Avec un token autoporteur (JWT), c'est beaucoup plus compliqué.
3. **Simplicité** : une simple `Map`, facile à comprendre et à tester. Mais tout est
   perdu au redémarrage de Tomcat, et tout le monde doit se reconnecter.

### Chaque requête protégée

1. Le client envoie `Authorization: Bearer <token>`.
2. `JaasAuthFilter` lance JAAS (`LoginContext("BiblioTechToken")`), qui appelle `TokenLoginModule`.
3. `TokenLoginModule` vérifie le token (existe, pas expiré), puis **relit le compte en base**.
   Un compte désactivé ou un rôle retiré s'applique donc dès la requête suivante.
4. Le filtre place un `JaasSecurityContext` sur la requête : `@RolesAllowed` et les
   ressources savent alors qui est connecté.

Aucune session HTTP : l'utilisateur est reconstruit à chaque requête.

| Cas | Code |
|---|---|
| pas de token, token faux ou expiré | 401 |
| connecté, mais sans le bon rôle (USER qui crée un livre) | 403 |

![401 et 403](docs/captures-tp3/12-securite-401-403.jpeg)

### Q5.2 : Subject, Principal, SecurityContext
- **Subject** : la personne authentifiée, avec toutes ses étiquettes. Standard **JAAS**
  (`javax.security.auth.Subject`).
- **Principal** : une étiquette sur le Subject (un nom, un rôle). C'est une interface standard
  de Java (`java.security.Principal`), utilisée par JAAS. Ses implémentations sont **mon code** :
  `UserPrincipal` et `RolePrincipal`.
- **SecurityContext** : la façon dont **JAX-RS** demande « qui est connecté ? » et « a-t-il ce
  rôle ? ». L'interface est standard JAX-RS, l'implémentation est **mon code** :
  `JaasSecurityContext`, qui répond à partir du Subject.

### Bonus B.1 : `getPath().startsWith("login")`, est-ce sûr ?
Non. Toute URL qui **commence** par « login » serait publique sans qu'on le veuille : un futur
`/api/login-history` ou `/api/loginAdmin/reset` passerait sans token. La sécurité dépendrait
du nom d'une URL.
**Correctif :** tout est protégé par défaut, et le filtre ne laisse passer que les méthodes
marquées explicitement `@PermitAll` (login, health, documentation). Il regarde la méthode Java
qui va répondre (`ResourceInfo`), pas le texte de l'URL.

## Exercice 6 : règles métier sécurisées

| Règle | Où | Code |
|---|---|---|
| Seul un ADMIN modifie le catalogue | `@RolesAllowed` **et** `LivreService` | 403 |
| Un USER emprunte seulement pour lui-même | `EmpruntService` | 403 |
| Un USER ne rend et ne voit que ses emprunts | `EmpruntService` | 403 |
| Livre sans exemplaire disponible | `EmpruntService` | 409 |
| Emprunt déjà rendu | `EmpruntService` | 409 |
| Deux mises à jour simultanées d'un livre | `@Version` sur `Livre` | 409 |

La ressource construit un `UtilisateurCourant` (login, étudiant, admin ?) et le passe au
service. Le service ne connaît pas JAX-RS : il lève sa propre `AccesRefuseException`,
traduite en 403 par le mapper.

![Règles métier : 403](docs/captures-tp3/14-regles-metier-403.jpeg)

### Q6.1 : Pourquoi la vérification dans le service ?
Parce que c'est une **règle métier** (« on n'emprunte que pour soi »), pas un détail HTTP.
Dans la ressource, elle ne protégerait que cette porte d'entrée : un batch, une autre API ou
un futur écran qui appelle le service passerait à côté. On mélangerait aussi les rôles des
couches (séparation des responsabilités). Et dans le service, la règle se teste directement,
sans serveur HTTP (`EmpruntSecuriteH2Test`).

### Q6.2 : La mise à jour perdue, et comment @Version la corrige
1. T1 lit le livre : 5 disponibles.
2. T2 lit le même livre : 5 disponibles.
3. T1 retire un exemplaire, écrit 4 et valide.
4. T2 retire un exemplaire **à partir de sa lecture**, écrit 4 et valide.
5. Résultat : 4 au lieu de 3. La modification de T1 a été écrasée.

Avec `@Version`, Hibernate ajoute `AND version = ?` à l'UPDATE et incrémente le numéro.
À l'étape 4, la version a changé : l'UPDATE ne touche aucune ligne, et Hibernate lève une
**`OptimisticLockException`**, que l'API transforme en **409**. Le client recharge et réessaie.
`VersionOptimisteH2Test` rejoue exactement ce scénario.

### Q6.3 : `@RolesAllowed` suffit-il ?
Pour l'instant oui, mais je ne compte pas dessus seul. C'est le principe de **défense en
profondeur** : plusieurs barrières indépendantes. Si un jour une ressource oublie
l'annotation, ou si le service est appelé autrement que par REST, `LivreService` refuse
quand même. Le test `un_user_ne_peut_pas_creer_de_livre_meme_en_appelant_le_service_directement`
le vérifie.

## Partie IV - Tests & qualité logicielle

## Exercices 7 et 8 : les tests

Trois niveaux de tests :

| Niveau | Outil | Base | Exemple |
|---|---|---|---|
| Unitaire | JUnit + Mockito | aucune | `LivreServiceTest` |
| Intégration service | JUnit + H2 | H2 en mémoire | `EmpruntSecuriteH2Test`, `LivrePaginationH2Test` |
| API de bout en bout | REST-Assured + Grizzly | H2 en mémoire | `EmpruntApiIT`, `AuthApiIT`, `OpenApiIT` |

`LivrePaginationH2Test` vérifie la pagination : 25 livres par pages de 10 donnent 10, 10, 5
puis une page vide, sans doublon. Une page négative devient la page 0, et la taille est
bornée entre 1 et 100.

Les tests d'API démarrent un petit serveur Grizzly avec notre vraie `JerseyConfig`.
Les requêtes passent donc par HTTP, le filtre JAAS, la validation et les mappers d'erreurs,
comme pour un vrai client. Avant chaque test, la base est vidée puis rechargée avec le même
jeu de données (3 livres, 2 étudiants, 2 comptes, aucun emprunt) : chaque test part du même
état et ne dépend pas des autres.

![Surefire](docs/captures-tp3/16-surefire-75-tests.jpeg)
![Failsafe](docs/captures-tp3/17-failsafe-23-it.jpeg)

### Q8.1 : Pourquoi tester l'API à travers HTTP ?
Un test de service ne voit pas ce qui se passe avant le service : le JSON, les annotations
JAX-RS, `@Valid`, le filtre d'authentification, `@RolesAllowed`, les mappers d'erreurs.
Un oubli à ce niveau (un `@RolesAllowed` manquant, un mauvais code HTTP) passerait inaperçu.
REST-Assured teste ce que le client reçoit vraiment : le code, les en-têtes et le JSON.
Ces tests ont d'ailleurs trouvé deux vrais défauts que mes curl ne montraient pas (voir
« Problèmes rencontrés »).

## Partie V - Industrialisation

## Exercice 9 : Surefire / Failsafe, logs, charge, documentation

### Q9.1 : Pourquoi séparer Surefire et Failsafe ?
Les deux sortes de tests n'ont pas le même rôle :
- les **tests unitaires** (`*Test`, Surefire, phase `test`) sont rapides, sans serveur ni base.
  On les lance à chaque build pour avoir un retour immédiat ;
- les **tests d'intégration** (`*IT`, Failsafe, phase `integration-test`) testent l'API
  complète à travers HTTP. Ils sont plus lents et ont besoin d'un environnement.

Maven enchaîne les phases dans l'ordre : `test` → `package` → `pre-integration-test` →
`integration-test` → `post-integration-test` → `verify`. Les tests d'intégration passent donc
après la construction du WAR, et l'environnement peut être préparé avant eux et nettoyé après.

**Les risques si on lance tout pendant `mvn test` :**
- **L'environnement n'est pas prêt.** Rien n'a été démarré (serveur, base, données). Les tests
  échouent alors que le code est bon, et l'équipe finit par ignorer les tests rouges.
- **Rien n'est nettoyé en cas d'échec.** Surefire arrête le build dès qu'un test échoue. Un
  serveur ou une base démarrés pour les tests restent allumés (port occupé au build suivant),
  et les données de test restent en base. Failsafe laisse `post-integration-test` faire le
  ménage, puis fait échouer le build à la phase `verify`.
- **Le retour est lent.** Si des tests de plusieurs dizaines de secondes se mélangent aux tests
  unitaires, on lance les tests moins souvent, ou on les saute avec `-DskipTests`.
- **On ne teste pas le bon objet.** Pendant `mvn test`, le WAR n'existe pas encore. Les tests
  d'intégration doivent vérifier ce qui sera livré.

Dans ce projet, `mvn package` lance les 75 tests unitaires et H2 en quelques secondes.
`mvn verify` lance en plus les 26 tests d'API REST-Assured.

## Logs JSON (Logback)

Les logs sortent en JSON, une ligne par événement (`logstash-logback-encoder`). Un outil comme
ELK ou Loki peut ensuite filtrer par champ : `status:500`, `user:alice`...

- Chaque requête produit une ligne `bibliotech.acces` : méthode, chemin, code, durée, utilisateur.
- Chaque requête reçoit un `requestId`, présent dans tous ses logs et renvoyé dans l'en-tête
  `X-Request-Id`. Le support retrouve ainsi toute l'histoire d'une requête.
- Les anciens `java.util.logging` passent par Logback grâce au pont `jul-to-slf4j`.
- En test, `logback-test.xml` garde un format texte lisible.

![Logs JSON](docs/captures-tp3/19-logs-json.jpeg)

### Bonus B.2 : pourquoi ne pas journaliser l'en-tête Authorization ?
Il contient le token. Les logs sont lus et copiés par beaucoup de monde (équipe, support,
outils externes) et gardés longtemps. Quelqu'un qui lit le token peut se faire passer pour
l'utilisateur tant qu'il est valide. C'est aussi une donnée personnelle au sens du RGPD :
sa fuite peut devoir être déclarée. Mon filtre ne journalise ni l'en-tête `Authorization`,
ni les corps de requête (mot de passe du login), ni la query string. Le `X-Request-Id` fourni
par le client est validé pour éviter l'injection de fausses lignes de log.

## Test de charge (k6)

Script : `load-test/livres.js`. On envoie 100 requêtes/s sur `GET /api/livres` pendant 30 s
(3000 requêtes), à débit fixe (`constant-arrival-rate`) : si le serveur ralentit, le test ne
ralentit pas avec lui. On se connecte une seule fois dans `setup()`. Le mot de passe est passé
avec `-e PASSWORD=...` et n'est pas écrit dans le dépôt.

Lancement : `k6 run -e PASSWORD=... load-test/livres.js`

| | 1er run (serveur à froid) | Run complet suivant (à chaud) |
|---|---|---|
| Requêtes envoyées | 2983 (19 abandonnées) | 3001 |
| Erreurs | 6 (0,20 %) | 0 |
| p50 | 4,04 ms | 2,15 ms |
| p95 | 15,32 ms | 3,12 ms |
| p99 | 103,5 ms | 3,92 ms |
| max | 10,16 s | 304 ms |

**Analyse.** À chaud, l'API tient 100 req/s sans erreur, avec un p99 sous 4 ms. Le premier
run montre l'effet du démarrage à froid : JIT pas encore actif, Hibernate qui prépare ses
requêtes et ouvre ses connexions. Cela donne une queue très lente (une requête de 10 s) et
quelques erreurs. Je regarde le p95/p99 et pas la moyenne : la moyenne du 1er run (22 ms) a
l'air correcte et cache la requête de 10 s.

**Limites.** Test fait en local (k6 et Tomcat sur la même machine, pas de réseau), sur un
petit catalogue (6 livres), et seulement en lecture. En production, il faudrait : chauffer
l'instance avant de lui envoyer du trafic, remplacer le pool de connexions intégré d'Hibernate
(HikariCP), et tester aussi les écritures, par exemple des emprunts concurrents.

![k6 à chaud](docs/captures-tp3/20-k6-resultats.jpeg)
![k6 à froid](docs/captures-tp3/20b-k6-a-froid.jpeg)

## Documentation OpenAPI 3

La documentation est générée par `swagger-jaxrs2-jakarta` à partir des annotations JAX-RS,
enrichies de `@Tag`, `@Operation` et `@ApiResponse`. Elle est servie par l'API :

- `GET /api/openapi.json`
- `GET /api/openapi.yaml`

Elle décrit chaque route, ses paramètres, ses codes de réponse et le schéma d'authentification
Bearer. Les routes protégées ont un cadenas. Pour la lire, il suffit de coller le YAML dans
editor.swagger.io. Les routes de démonstration de l'exercice 1 sont masquées (`@Hidden`).

Notre filtre JAAS refuse par défaut tout ce qui n'est pas `@PermitAll`. La doc est donc rendue
publique explicitement, par une sous-classe `OpenApiPublicResource`. En production, je la
réserverais au réseau interne : elle ne contient pas de secret, mais elle donne la carte
complète de l'API.

![OpenAPI](docs/captures-tp3/21-openapi-swagger-editor.jpeg)

## Problèmes rencontrés et solutions

**`@Valid` sans effet.** Au début, un DTO invalide passait quand même. Jersey ne lance pas
Bean Validation tout seul : il faut le module `jersey-bean-validation`. Une fois ajouté, les
erreurs sont revenues en 400.

**Mauvais scopes Maven.** `jakartaee-web-api` en `provided` cachait des bibliothèques dont
Jersey avait besoin au moment de l'exécution, et Yasson (JSON-B) était en `test`, donc absent
du WAR. Résultat : des erreurs au démarrage ou à la sérialisation JSON. Solution : ne garder
que `jakarta.servlet-api` en `provided` (Tomcat le fournit), et laisser Yasson arriver
normalement avec `jersey-media-json-binding`.

**`Map.of` et les valeurs `null`.** Dans `/params/query`, sans `?q=`, la réponse plantait :
`Map.of` refuse les valeurs `null`. J'utilise une `LinkedHashMap`, qui les accepte.

**Table `utilisateur` introuvable.** J'avais modifié `schema.sql` dans Eclipse sans l'exécuter
dans pgAdmin : la base ne changeait pas. Plus tard, un vieux script resté dans pgAdmin voulait
supprimer `etudiant` avant `utilisateur`, ce que la clé étrangère interdit. Comme pgAdmin
exécute tout dans une seule transaction, rien n'avait été modifié. Leçon : exécuter le script
à jour, et supprimer les tables dans l'ordre inverse des dépendances.

**Tokens refusés après un redémarrage.** Après un redémarrage de Tomcat, mes anciens tokens
donnaient 401. Ce n'était pas un bug : le `TokenStore` est en mémoire et se vide au
redémarrage (voir Q5.1). Il suffit de se reconnecter.

**Tests d'API : tout en 404.** J'avais démarré le serveur de test sur `.../api/`, alors que
`JerseyConfig` porte déjà `@ApplicationPath("/api")`. Les ressources étaient donc sous
`/api/api/...`. Correction : démarrer le serveur à la racine et laisser `@ApplicationPath`
ajouter `/api`, comme sous Tomcat.

**415 sur `POST /emprunts/{id}/retour`.** `@Consumes(JSON)` sur la classe s'appliquait aussi
à cette route sans corps. REST-Assured envoie un `Content-Type` form-urlencoded par défaut, et
Jersey refusait. Correction : `@Consumes(WILDCARD)` sur `retour()`. Le test a trouvé un vrai
défaut que curl ne montrait pas.

**`/health` en 503 dans les tests.** Le contrôle utilisait une requête propre à PostgreSQL,
qui échoue sous H2. Maintenant, il interroge le pilote JDBC (`isValid`,
`getDatabaseProductName`) : ça marche sur toutes les bases. Comme l'endpoint est public, il ne
renvoie pas la version de la base (information utile à un attaquant).

**Erreurs au premier test de charge.** Le premier run k6 avait 6 erreurs et une requête de
10 s. En relançant, tout était propre : c'était le démarrage à froid de la JVM et d'Hibernate
(voir l'analyse k6).

**OpenAPI : mauvaise URL de serveur.** Swagger ajoute le `@ApplicationPath("/api")` aux
chemins (`/api/livres`). J'avais aussi mis `/api` dans l'URL du serveur, ce qui donnait
`/bibliotech/api/api/livres` dans la doc. Le test `OpenApiIT` l'a détecté : l'URL du serveur
est maintenant `/bibliotech`. J'ai aussi masqué les routes de démonstration de l'exercice 1.