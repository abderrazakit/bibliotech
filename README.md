# BiblioTech : TP 03, Backend REST sécurisé, testé et industrialisable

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

![Tests des endpoints JAX-RS avec curl](docs/captures-tp3/01-jaxrs-endpoints-test.png)

Les quatre appels répondent en JSON : `/helloWorld`, `/params/query` avec et sans `?q=`
(le cas sans paramètre renvoie bien `null` au lieu de planter), et `/params/path/42`.