package com.bibliotech.api;

import jakarta.ws.rs.ApplicationPath;
import org.glassfish.jersey.jsonb.JsonBindingFeature;
import org.glassfish.jersey.server.ResourceConfig;

/**
 * Point d'entrée de l'API REST.
 * Toutes les ressources JAX-RS répondent sous /bibliotech/api/...
 */
@ApplicationPath("/api")
public class JerseyConfig extends ResourceConfig {

    public JerseyConfig() {
        // Jersey cherche les classes annotées @Path et @Provider dans ce package (et ses sous-packages)
        packages("com.bibliotech.api");
        // Conversion Java <-> JSON avec JSON-B
        register(JsonBindingFeature.class);
    }
}