package com.bibliotech.api.journal;

import static net.logstash.logback.argument.StructuredArguments.kv;

import jakarta.annotation.Priority;
import jakarta.ws.rs.Priorities;
import jakarta.ws.rs.container.ContainerRequestContext;
import jakarta.ws.rs.container.ContainerRequestFilter;
import jakarta.ws.rs.container.ContainerResponseContext;
import jakarta.ws.rs.container.ContainerResponseFilter;
import jakarta.ws.rs.ext.Provider;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.slf4j.MDC;

import java.security.Principal;
import java.util.UUID;
import java.util.regex.Pattern;

/**
 * Une ligne de log JSON par requête HTTP : méthode, chemin, code, durée, utilisateur.
 * Chaque requête reçoit un requestId :
 *  - mis dans le MDC → présent dans TOUS les logs émis pendant la requête (mapper d'erreurs, services...)
 *  - renvoyé au client dans l'en-tête X-Request-Id → il peut le donner au support.
 *
 * SÉCURITÉ (bonus B.2) : on ne journalise JAMAIS l'en-tête Authorization ni le corps des requêtes
 * (token, mot de passe du login). On ne journalise pas non plus la query string (elle peut contenir
 * des données personnelles).
 */
@Provider
@Priority(Priorities.AUTHENTICATION - 100)       // AVANT le filtre JAAS : on journalise aussi les 401
public class JournalRequetesFilter implements ContainerRequestFilter, ContainerResponseFilter {

    private static final Logger ACCES = LoggerFactory.getLogger("bibliotech.acces");

    public static final String EN_TETE = "X-Request-Id";
    private static final String MDC_REQUEST_ID = "requestId";
    private static final String DEBUT = "bibliotech.debutNanos";

    /** Un requestId fourni par le client n'est accepté que s'il est "propre" (anti log injection). */
    private static final Pattern ID_VALIDE = Pattern.compile("[A-Za-z0-9-]{8,64}");

    @Override
    public void filter(ContainerRequestContext requete) {
        requete.setProperty(DEBUT, System.nanoTime());

        String fourni = requete.getHeaderString(EN_TETE);
        String requestId = (fourni != null && ID_VALIDE.matcher(fourni).matches())
                ? fourni                                   // ex. transmis par un proxy / une autre API
                : UUID.randomUUID().toString();
        MDC.put(MDC_REQUEST_ID, requestId);
    }

    @Override
    public void filter(ContainerRequestContext requete, ContainerResponseContext reponse) {
        try {
            String requestId = MDC.get(MDC_REQUEST_ID);
            if (requestId != null) {
                reponse.getHeaders().putSingle(EN_TETE, requestId);
            }

            Object debut = requete.getProperty(DEBUT);
            long dureeMs = debut instanceof Long d ? (System.nanoTime() - d) / 1_000_000 : -1;

            Principal p = requete.getSecurityContext() == null ? null
                        : requete.getSecurityContext().getUserPrincipal();
            String user = p == null ? "anonyme" : p.getName();

            ACCES.info("{} {} {} {} {}",
                    kv("method", requete.getMethod()),
                    kv("path", requete.getUriInfo().getPath()),
                    kv("status", reponse.getStatus()),
                    kv("dureeMs", dureeMs),
                    kv("user", user));
        } finally {
            MDC.remove(MDC_REQUEST_ID);        // le thread va servir une autre requête : on nettoie
        }
    }
}