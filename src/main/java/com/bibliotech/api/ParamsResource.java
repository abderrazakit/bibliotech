package com.bibliotech.api;

import jakarta.annotation.security.PermitAll;
import jakarta.ws.rs.DefaultValue;
import jakarta.ws.rs.GET;
import jakarta.ws.rs.Path;
import jakarta.ws.rs.PathParam;
import jakarta.ws.rs.Produces;
import jakarta.ws.rs.QueryParam;
import jakarta.ws.rs.core.MediaType;

import java.util.LinkedHashMap;
import java.util.Map;
import io.swagger.v3.oas.annotations.Hidden;

/** Exercice 1.3 : lecture des paramètres d'URL (?q=...) et de chemin (/{id}). Public. */
@Path("/params")
@Produces(MediaType.APPLICATION_JSON)
@PermitAll
@Hidden                 // route de démonstration (exercice 1) : pas dans la doc officielle
public class ParamsResource {

    /** GET /api/params/query?q=java&limit=5 */
    @GET
    @Path("/query")
    public Map<String, Object> query(@QueryParam("q") String q,
                                     @DefaultValue("10") @QueryParam("limit") int limit) {
        // Map.of(...) refuserait q == null (appel sans ?q=) : on utilise une LinkedHashMap
        Map<String, Object> resultat = new LinkedHashMap<>();
        resultat.put("q", q);
        resultat.put("limit", limit);
        return resultat;
    }

    /** GET /api/params/path/42 */
    @GET
    @Path("/path/{id}")
    public Map<String, Object> path(@PathParam("id") long id) {
        return Map.of("id", id);
    }
}