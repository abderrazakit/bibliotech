package com.bibliotech.it;

import static io.restassured.RestAssured.given;

import com.bibliotech.api.JerseyConfig;
import com.bibliotech.model.Etudiant;
import com.bibliotech.model.Livre;
import com.bibliotech.model.Role;
import com.bibliotech.model.Utilisateur;
import com.bibliotech.security.JaasConfig;
import com.bibliotech.security.PasswordHasher;
import com.bibliotech.support.BaseDeTestH2;
import io.restassured.RestAssured;
import io.restassured.http.ContentType;
import java.net.URI;
import org.glassfish.grizzly.http.server.HttpServer;
import org.glassfish.jersey.grizzly2.httpserver.GrizzlyHttpServerFactory;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.BeforeEach;

/**
 * Base des tests d'API (exercice 8) : vraie API, vraies requêtes HTTP, vrai filtre JAAS.
 *  - un mini serveur Grizzly lance NOTRE JerseyConfig sur http://localhost:9998
 *    (le préfixe /api vient de @ApplicationPath, comme sous Tomcat : on ne le répète pas)
 *  - la base est H2 en mémoire (vidée avant chaque test par BaseDeTestH2)
 *  - exercice 7.3 : jeu de données connu, rechargé avant CHAQUE test
 *      3 livres, 2 étudiants, 2 comptes (admin, alice), aucun emprunt
 */
public abstract class BaseApiIT extends BaseDeTestH2 {

    protected static final int PORT = 9998;
    protected static final String MOT_DE_PASSE = "secret";

    private static HttpServer serveur;
    private static String empreinte;          // BCrypt de "secret", calculé une seule fois (coût 12 = lent)

    protected Livre cleanCode;                // 2 exemplaires
    protected Livre designPatterns;           // 3 exemplaires
    protected Livre refactoring;              // 1 seul exemplaire
    protected Etudiant alice;                 // a un compte USER
    protected Etudiant bob;                   // n'a pas de compte

    @BeforeAll
    static void demarrerServeur() {
        JaasConfig.charger();                                    // à la place du @WebListener de Tomcat
        empreinte = PasswordHasher.hash(MOT_DE_PASSE);

        // Racine du serveur SANS /api : @ApplicationPath("/api") de JerseyConfig l'ajoute déjà
        serveur = GrizzlyHttpServerFactory.createHttpServer(
                URI.create("http://localhost:" + PORT + "/"), new JerseyConfig());

        RestAssured.baseURI = "http://localhost";
        RestAssured.port = PORT;
        RestAssured.basePath = "/api";
        RestAssured.enableLoggingOfRequestAndResponseIfValidationFails();
    }

    @AfterAll
    static void arreterServeur() {
        if (serveur != null) {
            serveur.shutdownNow();
        }
    }

    /** Exercice 7.3 : jeu de données de test (s'exécute APRÈS viderLaBase() de BaseDeTestH2). */
    @BeforeEach
    void jeuDeDonnees() {
        cleanCode      = creerLivre("Clean Code", "Robert C. Martin", 2);
        designPatterns = creerLivre("Design Patterns", "Gamma et al.", 3);
        refactoring    = creerLivre("Refactoring", "Martin Fowler", 1);

        alice = creerEtudiant("ET123456", "Martin");
        bob   = creerEtudiant("ET234567", "Durand");

        utilisateurRepository.save(new Utilisateur("admin", empreinte, null, Role.ADMIN, Role.USER));
        utilisateurRepository.save(new Utilisateur("alice", empreinte, alice, Role.USER));
    }

    /** Se connecte via POST /api/login et renvoie le token. */
    protected static String token(String login) {
        return given()
                .contentType(ContentType.JSON)
                .body("{\"login\":\"" + login + "\",\"password\":\"" + MOT_DE_PASSE + "\"}")
            .when()
                .post("/login")
            .then()
                .statusCode(200)
                .extract().path("token");
    }

    /** Corps JSON d'un emprunt. */
    protected static String emprunt(Long livreId, Long etudiantId, int duree) {
        return "{\"livreId\":" + livreId + ",\"etudiantId\":" + etudiantId + ",\"dureeJours\":" + duree + "}";
    }
}