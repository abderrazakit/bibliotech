package com.bibliotech.it;

import static io.restassured.RestAssured.given;
import static org.hamcrest.Matchers.equalTo;
import static org.hamcrest.Matchers.everyItem;
import static org.hamcrest.Matchers.hasSize;

import io.restassured.http.ContentType;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

/** Emprunts de bout en bout : règles métier (403/409) et effet sur le stock. */
class EmpruntApiIT extends BaseApiIT {

    private String admin;
    private String user;          // alice

    @BeforeEach
    void connexion() {
        admin = token("admin");
        user = token("alice");
    }

    @Test
    void alice_emprunte_pour_elle_201_et_le_stock_baisse() {
        given().auth().oauth2(user).contentType(ContentType.JSON)
               .body(emprunt(cleanCode.getId(), alice.getId(), 14))
        .when().post("/emprunts")
        .then().statusCode(201).body("statut", equalTo("EN_COURS"));

        given().auth().oauth2(user)
        .when().get("/livres/" + cleanCode.getId())
        .then().body("exemplairesDisponibles", equalTo(1));            // 2 → 1
    }

    @Test
    void alice_ne_peut_pas_emprunter_pour_bob_403() {
        given().auth().oauth2(user).contentType(ContentType.JSON)
               .body(emprunt(cleanCode.getId(), bob.getId(), 14))
        .when().post("/emprunts")
        .then().statusCode(403);
    }

    @Test
    void alice_ne_voit_que_ses_emprunts_et_l_admin_voit_tout() {
        given().auth().oauth2(admin).contentType(ContentType.JSON)
               .body(emprunt(cleanCode.getId(), alice.getId(), 14)).post("/emprunts");
        given().auth().oauth2(admin).contentType(ContentType.JSON)
               .body(emprunt(designPatterns.getId(), bob.getId(), 14)).post("/emprunts");

        given().auth().oauth2(user).when().get("/emprunts")
               .then().statusCode(200).body("$", hasSize(1))
               .body("etudiantId", everyItem(equalTo(alice.getId().intValue())));

        given().auth().oauth2(admin).when().get("/emprunts")
               .then().statusCode(200).body("$", hasSize(2));
    }

    @Test
    void le_dernier_exemplaire_ne_peut_etre_emprunte_qu_une_fois_409() {
        given().auth().oauth2(admin).contentType(ContentType.JSON)
               .body(emprunt(refactoring.getId(), alice.getId(), 14))
        .when().post("/emprunts").then().statusCode(201);

        given().auth().oauth2(admin).contentType(ContentType.JSON)
               .body(emprunt(refactoring.getId(), bob.getId(), 14))
        .when().post("/emprunts").then().statusCode(409);
    }

    @Test
    void alice_ne_peut_pas_rendre_l_emprunt_de_bob_403() {
        int id = given().auth().oauth2(admin).contentType(ContentType.JSON)
                        .body(emprunt(cleanCode.getId(), bob.getId(), 14))
                 .when().post("/emprunts")
                 .then().statusCode(201).extract().path("id");

        given().auth().oauth2(user)
        .when().post("/emprunts/" + id + "/retour")
        .then().statusCode(403);
    }

    @Test
    void retour_200_puis_double_retour_409() {
        int id = given().auth().oauth2(user).contentType(ContentType.JSON)
                        .body(emprunt(cleanCode.getId(), alice.getId(), 14))
                 .when().post("/emprunts")
                 .then().statusCode(201).extract().path("id");

        given().auth().oauth2(user).when().post("/emprunts/" + id + "/retour")
               .then().statusCode(200).body("statut", equalTo("RENDU"));

        given().auth().oauth2(user).when().post("/emprunts/" + id + "/retour")
               .then().statusCode(409);
    }

    @Test
    void une_duree_invalide_renvoie_400() {
        given().auth().oauth2(user).contentType(ContentType.JSON)
               .body(emprunt(cleanCode.getId(), alice.getId(), 0))
        .when().post("/emprunts")
        .then().statusCode(400);
    }
}