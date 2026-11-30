package com.bibliotech.api.securite;

import com.bibliotech.api.erreur.ErreurApi;
import com.bibliotech.security.JaasConfig;
import com.bibliotech.security.JaasSecurityContext;
import com.bibliotech.security.TokenCallbackHandler;
import jakarta.annotation.Priority;
import jakarta.annotation.security.PermitAll;
import jakarta.annotation.security.RolesAllowed;
import jakarta.ws.rs.Priorities;
import jakarta.ws.rs.container.ContainerRequestContext;
import jakarta.ws.rs.container.ContainerRequestFilter;
import jakarta.ws.rs.container.ResourceInfo;
import jakarta.ws.rs.core.Context;
import jakarta.ws.rs.core.HttpHeaders;
import jakarta.ws.rs.ext.Provider;

import javax.security.auth.login.LoginContext;
import javax.security.auth.login.LoginException;
import java.lang.reflect.Method;

/**
 * Filtre d'AUTHENTIFICATION, exécuté avant chaque requête (et avant @RolesAllowed).
 * - Méthode marquée @PermitAll → publique, pas de contrôle.
 * - Sinon : header "Authorization: Bearer <token>" obligatoire, vérifié par JAAS (TokenLoginModule).
 * Aucune session HTTP : l'utilisateur est reconstruit à chaque requête (stateless).
 *
 * Tout est protégé PAR DÉFAUT : on ne se fie jamais à la forme de l'URL (voir Bonus B.1).
 */
@Provider
@Priority(Priorities.AUTHENTICATION)
public class JaasAuthFilter implements ContainerRequestFilter {

    private static final String PREFIXE = "Bearer ";

    /** La méthode Java qui va répondre à cette requête (fournie par Jersey). */
    @Context
    private ResourceInfo resourceInfo;

    @Override
    public void filter(ContainerRequestContext ctx) {
        if (estPublique()) {
            return;
        }

        String auth = ctx.getHeaderString(HttpHeaders.AUTHORIZATION);
        if (auth == null || !auth.startsWith(PREFIXE) || auth.substring(PREFIXE.length()).isBlank()) {
            ctx.abortWith(ErreurApi.nonAuthentifie("Token manquant : connectez-vous via POST /api/login."));
            return;
        }
        String token = auth.substring(PREFIXE.length()).trim();

        try {
            LoginContext loginCtx = new LoginContext(JaasConfig.TOKEN, new TokenCallbackHandler(token));
            loginCtx.login();                                  // → TokenLoginModule
            boolean https = ctx.getSecurityContext() != null && ctx.getSecurityContext().isSecure();
            ctx.setSecurityContext(new JaasSecurityContext(loginCtx.getSubject(), https));
        } catch (LoginException e) {
            ctx.abortWith(ErreurApi.nonAuthentifie("Token invalide ou expiré : reconnectez-vous."));
        }
    }

    /**
     * Publique seulement si la MÉTHODE (ou sa classe, sans @RolesAllowed sur la méthode)
     * porte @PermitAll. Une URL inconnue (pas de méthode) n'est jamais publique.
     */
    private boolean estPublique() {
        Method methode = resourceInfo.getResourceMethod();
        Class<?> classe = resourceInfo.getResourceClass();
        if (methode == null || classe == null) {
            return false;
        }
        if (methode.isAnnotationPresent(PermitAll.class)) {
            return true;
        }
        if (methode.isAnnotationPresent(RolesAllowed.class)) {
            return false;
        }
        return classe.isAnnotationPresent(PermitAll.class);
    }
}