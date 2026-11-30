package com.bibliotech.api;

import com.bibliotech.service.EmpruntService;
import com.bibliotech.service.EtudiantService;
import com.bibliotech.service.LivreService;
import com.bibliotech.service.SanteService;
import jakarta.ws.rs.ApplicationPath;
import org.glassfish.jersey.internal.inject.AbstractBinder;
import org.glassfish.jersey.jsonb.JsonBindingFeature;
import org.glassfish.jersey.server.ResourceConfig;
import org.glassfish.jersey.server.filter.RolesAllowedDynamicFeature;

/**
 * Point d'entrée de l'API REST.
 * Toutes les ressources JAX-RS répondent sous /bibliotech/api/...
 */
@ApplicationPath("/api")
public class JerseyConfig extends ResourceConfig {

    public JerseyConfig() {
        // Ressources (@Path), mappers d'erreurs et filtre de sécurité (@Provider) de ce package
        packages("com.bibliotech.api");

        // Conversion Java <-> JSON avec JSON-B
        register(JsonBindingFeature.class);

        // Active @RolesAllowed / @PermitAll / @DenyAll (sinon Jersey les ignore)
        register(RolesAllowedDynamicFeature.class);

        // Injection (@Inject) : on indique à HK2 quels objets fournir.
        // Les services n'ont pas d'état : une seule instance partagée suffit.
        register(new AbstractBinder() {
            @Override
            protected void configure() {
                bind(new LivreService()).to(LivreService.class);
                bind(new EmpruntService()).to(EmpruntService.class);
                bind(new EtudiantService()).to(EtudiantService.class);
                bind(new SanteService()).to(SanteService.class);
            }
        });
    }
}