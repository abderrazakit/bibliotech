package com.bibliotech.api.erreur;

import com.bibliotech.model.AccesRefuseException;
import com.bibliotech.model.LivreIndisponibleException;
import com.bibliotech.model.RessourceIntrouvableException;
import com.bibliotech.model.ValidationException;
import jakarta.json.bind.JsonbException;
import jakarta.persistence.OptimisticLockException;
import jakarta.ws.rs.ForbiddenException;
import jakarta.ws.rs.ProcessingException;
import jakarta.ws.rs.WebApplicationException;
import jakarta.ws.rs.core.Response;
import jakarta.ws.rs.ext.ExceptionMapper;
import jakarta.ws.rs.ext.Provider;

import java.util.Map;
import java.util.logging.Level;
import java.util.logging.Logger;

/**
 * Exercices 3.2, 4 et 6 : gestion CENTRALISÉE de toutes les autres erreurs.
 * Chaque exception devient une réponse JSON avec le bon code HTTP.
 * Une erreur imprévue donne un 500 SANS détail technique pour le client,
 * mais avec la trace complète dans les logs du serveur.
 */
@Provider
public class ApiExceptionMapper implements ExceptionMapper<Throwable> {

    private static final Logger LOG = Logger.getLogger(ApiExceptionMapper.class.getName());

    @Override
    public Response toResponse(Throwable ex) {
        // Cas où l'exception utile est "emballée" dans une autre (ex. au commit de la transaction)
        if (contient(ex, OptimisticLockException.class)) {
            return ErreurApi.reponse(409,
                    "Ce livre vient d'être modifié par une autre requête. Rechargez-le puis réessayez.");
        }
        if (contient(ex, JsonbException.class)) {
            return ErreurApi.reponse(400, "Le corps de la requête n'est pas un JSON valide.");
        }

        return switch (ex) {
            // 400 : règles de validation des entités (ex. année dans le futur)
            case ValidationException v -> ErreurApi.violations(v.getErreurs().entrySet().stream()
                    .map(e -> Map.of("field", e.getKey(), "error", e.getValue()))
                    .toList());

            // 403 : connecté, mais pas le droit (règle métier du service)
            case AccesRefuseException a -> ErreurApi.reponse(403, a.getMessage());

            // 404 : livre, étudiant ou emprunt inexistant
            case RessourceIntrouvableException r -> ErreurApi.reponse(404, r.getMessage());

            // 409 : conflits métier
            case LivreIndisponibleException l -> ErreurApi.reponse(409, l.getMessage());
            case IllegalStateException i       -> ErreurApi.reponse(409, i.getMessage());

            // 400 : autre donnée refusée par un service (ex. durée négative)
            case IllegalArgumentException a    -> ErreurApi.reponse(400, a.getMessage());

            // 400 : corps illisible (JSON mal formé)
            case ProcessingException p ->
                    ErreurApi.reponse(400, "Le corps de la requête n'est pas un JSON valide.");

            // 403 : refusé par @RolesAllowed (avant la sous-classe générale WebApplicationException)
            case ForbiddenException f ->
                    ErreurApi.reponse(403, "Accès refusé : cette opération est réservée à un autre rôle.");

            // Erreurs HTTP de JAX-RS : 404 (NotFoundException), 405, 415... on garde leur code
            case WebApplicationException w ->
                    ErreurApi.reponse(w.getResponse().getStatus(), w.getMessage());

            // 500 : bug imprévu → on le journalise, et on ne montre AUCUN détail au client
            default -> {
                LOG.log(Level.SEVERE, "Erreur interne non prévue", ex);
                yield ErreurApi.reponse(500, "Erreur interne du serveur.");
            }
        };
    }

    /** Vrai si l'exception, ou une de ses causes, est du type demandé. */
    private static boolean contient(Throwable ex, Class<? extends Throwable> type) {
        for (Throwable t = ex; t != null; t = t.getCause()) {
            if (type.isInstance(t)) {
                return true;
            }
        }
        return false;
    }
}