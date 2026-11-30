package com.bibliotech.api;

import com.bibliotech.service.SanteService;
import jakarta.annotation.security.PermitAll;
import jakarta.inject.Inject;
import jakarta.ws.rs.GET;
import jakarta.ws.rs.Path;
import jakarta.ws.rs.Produces;
import jakarta.ws.rs.core.MediaType;
import jakarta.ws.rs.core.Response;

import java.util.Map;

/** GET /api/health : l'API et la base répondent-elles ? Public (utilisé par la supervision). */
@Path("/health")
@Produces(MediaType.APPLICATION_JSON)
@PermitAll
public class HealthResource {

    @Inject
    SanteService santeService;

    @GET
    public Response health() {
        try {
            return Response.ok(Map.of("status", "UP",
                                      "database", santeService.versionBase())).build();
        } catch (RuntimeException e) {
            return Response.status(Response.Status.SERVICE_UNAVAILABLE)          // 503
                           .entity(Map.of("status", "DOWN",
                                          "error", String.valueOf(e.getMessage())))
                           .build();
        }
    }
}