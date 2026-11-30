package com.bibliotech.it;

import static io.restassured.RestAssured.given;
import static org.hamcrest.Matchers.containsString;
import static org.hamcrest.Matchers.equalTo;
import static org.hamcrest.Matchers.hasKey;
import static org.hamcrest.Matchers.not;

import org.junit.jupiter.api.Test;

/** Exercice 9.4 : la documentation OpenAPI est publique et décrit bien l'API. */
class OpenApiIT extends BaseApiIT {

    @Test
    void openapi_json_est_public_et_decrit_les_routes() {
        // Swagger ajoute le @ApplicationPath("/api") : les chemins sont /api/livres, /api/login...
        given().when().get("/openapi.json")
               .then().statusCode(200)
                      .body("openapi", containsString("3."))
                      .body("info.title", equalTo("BiblioTech API"))
                      .body("servers[0].url", equalTo("/bibliotech"))
                      .body("paths", hasKey("/api/livres"))
                      .body("paths.'/api/livres'", hasKey("get"))
                      .body("paths.'/api/livres'", hasKey("post"))
                      .body("paths.'/api/emprunts/{id}/retour'", hasKey("post"))
                      .body("paths", hasKey("/api/login"))
                      .body("components.securitySchemes.bearer.scheme", equalTo("bearer"));
    }

    @Test
    void les_routes_de_demonstration_ne_sont_pas_documentees() {
        given().when().get("/openapi.json")
               .then().statusCode(200)
                      .body("paths", not(hasKey("/api/helloWorld")))
                      .body("paths", not(hasKey("/api/params/query")));
    }

    @Test
    void openapi_existe_aussi_en_yaml() {
        given().when().get("/openapi.yaml")
               .then().statusCode(200)
                      .body(containsString("BiblioTech API"));
    }
}