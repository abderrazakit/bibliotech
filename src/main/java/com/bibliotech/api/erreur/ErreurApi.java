package com.bibliotech.api.erreur;

import jakarta.ws.rs.core.MediaType;
import jakarta.ws.rs.core.Response;

import java.time.Instant;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * Construit les réponses d'erreur de l'API, toujours au même format JSON :
 * { "status": 404, "error": "Not Found", "message": "...", "timestamp": "..." }
 */
public final class ErreurApi {

    private ErreurApi() {}

    /** Erreur simple : un code HTTP et un message lisible. */
    public static Response reponse(int status, String message) {
        Map<String, Object> corps = new LinkedHashMap<>();
        corps.put("status", status);
        corps.put("error", libelle(status));
        corps.put("message", message);
        corps.put("timestamp", Instant.now().toString());
        return construire(status, corps);
    }

    /** Erreur 400 avec le détail champ par champ. */
    public static Response violations(List<Map<String, String>> violations) {
        Map<String, Object> corps = new LinkedHashMap<>();
        corps.put("status", 400);
        corps.put("error", "Bad Request");
        corps.put("violations", violations);
        corps.put("timestamp", Instant.now().toString());
        return construire(400, corps);
    }

    /** 401 + header WWW-Authenticate (exigé par la norme HTTP pour un 401). */
    public static Response nonAuthentifie(String message) {
        return Response.fromResponse(reponse(401, message))
                       .header("WWW-Authenticate", "Bearer realm=\"bibliotech\"")
                       .build();
    }

    private static Response construire(int status, Map<String, Object> corps) {
        return Response.status(status)
                       .type(MediaType.APPLICATION_JSON_TYPE)    // toujours du JSON, jamais de HTML
                       .entity(corps)
                       .build();
    }

    /** "Not Found" pour 404, "Conflict" pour 409, etc. */
    private static String libelle(int status) {
        Response.Status s = Response.Status.fromStatusCode(status);
        return s != null ? s.getReasonPhrase() : "Error";
    }
}