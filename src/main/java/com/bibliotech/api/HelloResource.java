package com.bibliotech.api;

import jakarta.annotation.security.PermitAll;
import jakarta.ws.rs.GET;
import jakarta.ws.rs.Path;
import jakarta.ws.rs.Produces;
import jakarta.ws.rs.core.MediaType;

import java.time.Instant;
import java.util.Map;
import io.swagger.v3.oas.annotations.Hidden;

/** Exercice 1.3 : premier endpoint, pour vérifier que JAX-RS fonctionne. Public. */
@Path("/helloWorld")
@Produces(MediaType.APPLICATION_JSON)
@PermitAll
@Hidden                 // route de démonstration (exercice 1) : pas dans la doc officielle
public class HelloResource {

    @GET
    public Map<String, String> hello() {
        return Map.of("message", "Hello REST World !",
                      "timestamp", Instant.now().toString());
    }
}