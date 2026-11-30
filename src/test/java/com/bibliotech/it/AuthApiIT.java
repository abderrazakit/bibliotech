package com.bibliotech.it;

import static io.restassured.RestAssured.given;
import static org.hamcrest.Matchers.containsString;
import static org.hamcrest.Matchers.equalTo;
import static org.hamcrest.Matchers.hasItems;
import static org.hamcrest.Matchers.notNullValue;

import io.restassured.http.ContentType;
import org.junit.jupiter.api.Test;

/** Authentification JAAS de bout en bout : login, token, filtre (401). */
class AuthApiIT extends BaseApiIT {

    @Test
    void health_est_public() {
        given().when().get("/health")
               .then().statusCode(200).body("status", equalTo("UP"));
    }

    @Test
    void login_correct_renvoie_un_token_bearer_et_les_roles() {
        given().contentType(ContentType.JSON)
               .body("{\"login\":\"admin\",\"password\":\"secret\"}")
        .when().post("/login")
        .then().statusCode(200)
               .body("token", notNullValue())
               .body("tokenType", equalTo("Bearer"))
               .body("roles", hasItems("ADMIN", "USER"));
    }

    @Test
    void mauvais_mot_de_passe_et_login_inconnu_donnent_le_meme_401() {
        String message = "Identifiant ou mot de passe incorrect.";

        given().contentType(ContentType.JSON).body("{\"login\":\"alice\",\"password\":\"faux\"}")
        .when().post("/login")
        .then().statusCode(401).header("WWW-Authenticate", containsString("Bearer"))
               .body("message", equalTo(message));

        // Même réponse : impossible de deviner quels logins existent (anti-énumération)
        given().contentType(ContentType.JSON).body("{\"login\":\"personne\",\"password\":\"faux\"}")
        .when().post("/login")
        .then().statusCode(401).body("message", equalTo(message));
    }

    @Test
    void login_avec_champs_vides_renvoie_400() {
        given().contentType(ContentType.JSON).body("{\"login\":\"\",\"password\":\"\"}")
        .when().post("/login")
        .then().statusCode(400);
    }

    @Test
    void sans_token_l_api_renvoie_401() {
        given().when().get("/livres")
               .then().statusCode(401).header("WWW-Authenticate", containsString("Bearer"));
    }

    @Test
    void avec_un_token_invente_l_api_renvoie_401() {
        given().header("Authorization", "Bearer token-invente")
        .when().get("/livres")
        .then().statusCode(401).body("message", containsString("invalide"));
    }

    @Test
    void avec_un_token_valide_l_api_repond() {
        given().header("Authorization", "Bearer " + token("alice"))
        .when().get("/livres")
        .then().statusCode(200);
    }
}