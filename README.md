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