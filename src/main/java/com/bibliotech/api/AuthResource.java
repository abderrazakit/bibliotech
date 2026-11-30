package com.bibliotech.api;

import com.bibliotech.api.dto.LoginRequest;
import com.bibliotech.api.erreur.ErreurApi;
import com.bibliotech.security.JaasConfig;
import com.bibliotech.security.RolePrincipal;
import com.bibliotech.security.SimpleCallbackHandler;
import com.bibliotech.security.TokenStore;
import jakarta.annotation.security.PermitAll;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotNull;
import jakarta.ws.rs.Consumes;
import jakarta.ws.rs.POST;
import jakarta.ws.rs.Path;
import jakarta.ws.rs.Produces;
import jakarta.ws.rs.core.MediaType;
import jakarta.ws.rs.core.Response;

import javax.security.auth.Subject;
import javax.security.auth.login.LoginContext;
import javax.security.auth.login.LoginException;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.logging.Logger;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.tags.Tag;

/**
 * POST /api/login : vérifie login + mot de passe avec JAAS, puis renvoie un token.
 * Le client renverra ce token à chaque requête (header "Authorization: Bearer ...").
 */
@Path("/login")
@Produces(MediaType.APPLICATION_JSON)
@Consumes(MediaType.APPLICATION_JSON)
@Tag(name = "Authentification")
public class AuthResource {

    private static final Logger LOG = Logger.getLogger(AuthResource.class.getName());

    @POST
    @PermitAll                                    // public : c'est ici qu'on obtient son token
    @Operation(summary = "Se connecter (public)",
    description = "Vérifie login + mot de passe via JAAS (DbLoginModule) et renvoie un token Bearer valable 1 h.")
    @ApiResponse(responseCode = "200", description = "Token, type, durée de vie, utilisateur et rôles")
    @ApiResponse(responseCode = "400", description = "Login ou mot de passe vide")
    @ApiResponse(responseCode = "401", description = "Identifiant ou mot de passe incorrect (même message dans tous les cas)")
    public Response login(@Valid @NotNull LoginRequest req) {
        try {
            LoginContext ctx = new LoginContext(JaasConfig.LOGIN,
                    new SimpleCallbackHandler(req.login(), req.password()));
            ctx.login();                                       // → DbLoginModule.login() puis commit()
            Subject subject = ctx.getSubject();

            String token = TokenStore.issue(subject);
            List<String> roles = subject.getPrincipals(RolePrincipal.class).stream()
                    .map(RolePrincipal::getName)
                    .sorted()
                    .toList();

            Map<String, Object> corps = new LinkedHashMap<>();
            corps.put("token", token);
            corps.put("tokenType", "Bearer");
            corps.put("expiresIn", TokenStore.DUREE_DE_VIE.toSeconds());
            corps.put("user", req.login());
            corps.put("roles", roles);
            return Response.ok(corps).build();

        } catch (LoginException e) {
            // La vraie raison reste dans les logs du serveur (jamais le mot de passe).
            // Retours à la ligne retirés du login : un attaquant ne peut pas fabriquer de fausses lignes de log.
            LOG.info("Échec de connexion pour '" + req.login().replaceAll("[\\r\\n]", "_")
                    + "' : " + e.getMessage());
            // Au client : TOUJOURS le même message, qu'il s'agisse d'un login inconnu ou d'un mauvais mot de passe
            return ErreurApi.nonAuthentifie("Identifiant ou mot de passe incorrect.");
        }
    }
}