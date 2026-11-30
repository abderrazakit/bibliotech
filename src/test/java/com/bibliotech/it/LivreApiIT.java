package com.bibliotech.it;

import static io.restassured.RestAssured.given;
import static org.hamcrest.Matchers.containsString;
import static org.hamcrest.Matchers.equalTo;
import static org.hamcrest.Matchers.hasSize;
import static org.hamcrest.Matchers.notNullValue;

import io.restassured.http.ContentType;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

/** Catalogue de bout en bout : codes HTTP, pagination, droits USER / ADMIN. */
class LivreApiIT extends BaseApiIT {

    private static final String NOUVEAU_LIVRE =
            "{\"titre\":\"Effective Java\",\"auteur\":\"Joshua Bloch\",\"anneePublication\":2018,\"exemplairesTotal\":4}";

    private String admin;
    private String user;

    @BeforeEach
    void connexion() {
        admin = token("admin");
        user = token("alice");
    }

    @Test
    void la_liste_renvoie_les_3_livres_du_jeu_de_donnees() {
        given().auth().oauth2(user)
        .when().get("/livres")
        .then().statusCode(200).body("$", hasSize(3));
    }

    @Test
    void la_pagination_fonctionne_a_travers_l_api() {
        given().auth().oauth2(user).queryParam("page", 0).queryParam("size", 2)
        .when().get("/livres").then().statusCode(200).body("$", hasSize(2));

        given().auth().oauth2(user).queryParam("page", 1).queryParam("size", 2)
        .when().get("/livres").then().statusCode(200).body("$", hasSize(1));
    }

    @Test
    void la_recherche_filtre_par_titre() {
        given().auth().oauth2(user).queryParam("q", "clean")
        .when().get("/livres")
        .then().statusCode(200).body("$", hasSize(1)).body("[0].titre", equalTo("Clean Code"));
    }

    @Test
    void un_livre_inexistant_renvoie_404_en_json() {
        given().auth().oauth2(user)
        .when().get("/livres/999999")
        .then().statusCode(404).contentType(ContentType.JSON).body("status", equalTo(404));
    }

    @Test
    void un_user_ne_peut_pas_creer_de_livre() {
        given().auth().oauth2(user).contentType(ContentType.JSON).body(NOUVEAU_LIVRE)
        .when().post("/livres")
        .then().statusCode(403);
    }

    @Test
    void un_admin_cree_un_livre_201_avec_location_puis_on_le_relit() {
        String location =
            given().auth().oauth2(admin).contentType(ContentType.JSON).body(NOUVEAU_LIVRE)
            .when().post("/livres")
            .then().statusCode(201)
                   .header("Location", containsString("/api/livres/"))
                   .body("id", notNullValue())
                   .body("exemplairesDisponibles", equalTo(4))
                   .extract().header("Location");

        given().auth().oauth2(user)
        .when().get(location)
        .then().statusCode(200).body("titre", equalTo("Effective Java"));
    }

    @Test
    void un_livre_invalide_renvoie_400_avec_les_violations() {
        given().auth().oauth2(admin).contentType(ContentType.JSON)
               .body("{\"titre\":\"\",\"auteur\":\"X\",\"anneePublication\":1200,\"exemplairesTotal\":-1}")
        .when().post("/livres")
        .then().statusCode(400).body("violations.size()", equalTo(3));
    }

    @Test
    void supprimer_un_livre_emprunte_renvoie_409() {
        given().auth().oauth2(admin).contentType(ContentType.JSON)
               .body(emprunt(cleanCode.getId(), alice.getId(), 14))
        .when().post("/emprunts").then().statusCode(201);

        given().auth().oauth2(admin)
        .when().delete("/livres/" + cleanCode.getId())
        .then().statusCode(409);
    }

    @Test
    void supprimer_un_livre_sans_emprunt_renvoie_204_puis_404() {
        given().auth().oauth2(admin)
        .when().delete("/livres/" + designPatterns.getId())
        .then().statusCode(204);

        given().auth().oauth2(user)
        .when().get("/livres/" + designPatterns.getId())
        .then().statusCode(404);
    }
}