package com.bibliotech.api;

import com.bibliotech.service.SanteService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.tags.Tag;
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
@Tag(name = "Supervision")
public class HealthResource {

    @Inject
    SanteService sante;

    @GET
    @Operation(summary = "État de l'application et de la base (public)")
    @ApiResponse(responseCode = "200", description = "Application et base disponibles")
    @ApiResponse(responseCode = "503", description = "Base de données injoignable")
    public Response health() {
        SanteService.Etat etat = sante.verifier();

        Map<String, Object> corps = new LinkedHashMap<>();
        corps.put("status", etat.ok() ? "UP" : "DOWN");
        corps.put("database", etat.ok() ? etat.database() : "DOWN");

        return Response.status(etat.ok() ? 200 : 503).entity(corps).build();
    }
}