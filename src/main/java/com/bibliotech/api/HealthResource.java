package com.bibliotech.api;

import com.bibliotech.service.SanteService;
import jakarta.annotation.security.PermitAll;
import jakarta.inject.Inject;
import jakarta.ws.rs.GET;
import jakarta.ws.rs.Path;
import jakarta.ws.rs.Produces;
import jakarta.ws.rs.core.MediaType;
import jakarta.ws.rs.core.Response;

import java.util.LinkedHashMap;
import java.util.Map;

/**
 * GET /api/health : état de l'application, PUBLIC (pas de token).
 *  200 {"status":"UP","database":"PostgreSQL"}
 *  503 {"status":"DOWN","database":"DOWN"}
 * Utilisé par un load balancer / Kubernetes pour savoir si l'instance peut recevoir du trafic.
 */
@Path("/health")
@Produces(MediaType.APPLICATION_JSON)
@PermitAll
public class HealthResource {

    @Inject
    SanteService sante;

    @GET
    public Response health() {
        SanteService.Etat etat = sante.verifier();

        Map<String, Object> corps = new LinkedHashMap<>();
        corps.put("status", etat.ok() ? "UP" : "DOWN");
        corps.put("database", etat.ok() ? etat.database() : "DOWN");

        return Response.status(etat.ok() ? 200 : 503).entity(corps).build();
    }
}