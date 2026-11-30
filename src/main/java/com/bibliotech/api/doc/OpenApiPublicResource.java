package com.bibliotech.api.doc;

import io.swagger.v3.jaxrs2.integration.resources.OpenApiResource;
import io.swagger.v3.oas.annotations.Hidden;
import io.swagger.v3.oas.integration.SwaggerConfiguration;
import io.swagger.v3.oas.models.Components;
import io.swagger.v3.oas.models.OpenAPI;
import io.swagger.v3.oas.models.info.Info;
import io.swagger.v3.oas.models.security.SecurityScheme;
import io.swagger.v3.oas.models.servers.Server;
import jakarta.annotation.security.PermitAll;
import jakarta.ws.rs.Path;

import java.util.Set;

/**
 * Exercice 9.4 : sert la documentation OpenAPI 3 de l'API.
 *   GET /api/openapi.json   GET /api/openapi.yaml
 * Swagger lit les annotations JAX-RS des ressources de com.bibliotech.api et génère le document.
 * Les chemins générés contiennent déjà /api (lu dans @ApplicationPath de JerseyConfig) :
 * l'URL du serveur n'est donc que la racine de l'application (/bibliotech).
 *
 * Pourquoi une sous-classe ? Notre JaasAuthFilter refuse tout ce qui n'est pas @PermitAll
 * (deny by default). On rend donc la documentation publique explicitement, ici et nulle part ailleurs.
 */
@Path("/openapi.{type:json|yaml}")
@PermitAll
@Hidden                                    // la route de la doc n'apparaît pas dans la doc
public class OpenApiPublicResource extends OpenApiResource {

    /** Nom du schéma de sécurité, référencé par @SecurityRequirement(name = ...) dans les ressources. */
    public static final String BEARER = "bearer";

    public OpenApiPublicResource() {
        setOpenApiConfiguration(new SwaggerConfiguration()
                .openAPI(definition())
                .resourcePackages(Set.of("com.bibliotech.api"))
                .prettyPrint(true));
    }

    private static OpenAPI definition() {
        return new OpenAPI()
                .info(new Info()
                        .title("BiblioTech API")
                        .version("3.0.0")
                        .description("API REST de la bibliothèque : catalogue, emprunts, authentification JAAS. "
                                + "Se connecter avec POST /api/login, puis envoyer le token dans "
                                + "l'en-tête Authorization: Bearer <token>."))
                // Racine de l'application : les chemins (/api/livres...) contiennent déjà /api
                .addServersItem(new Server().url("/bibliotech").description("Tomcat local"))
                .components(new Components().addSecuritySchemes(BEARER, new SecurityScheme()
                        .type(SecurityScheme.Type.HTTP)
                        .scheme("bearer")
                        .description("Token opaque obtenu via POST /api/login (valable 1 h).")));
    }
}