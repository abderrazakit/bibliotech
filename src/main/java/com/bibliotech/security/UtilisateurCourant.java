package com.bibliotech.security;

import com.bibliotech.model.AccesRefuseException;
import jakarta.ws.rs.core.SecurityContext;

/**
 * "Qui fait l'appel", transmis aux services. Construit par la ressource à partir du SecurityContext,
 * pour que les services n'aient pas à connaître JAX-RS.
 *
 * @param login      login de l'utilisateur connecté
 * @param etudiantId son étudiant (null pour un bibliothécaire)
 * @param admin      vrai s'il a le rôle ADMIN
 */
public record UtilisateurCourant(String login, Long etudiantId, boolean admin) {

    /** Construit l'utilisateur courant à partir du contexte de sécurité de la requête. */
    public static UtilisateurCourant depuis(SecurityContext sec) {
        if (sec == null || !(sec.getUserPrincipal() instanceof UserPrincipal user)) {
            throw new AccesRefuseException("Utilisateur non identifié.");
        }
        return new UtilisateurCourant(user.getName(), user.getEtudiantId(), sec.isUserInRole("ADMIN"));
    }

    /** Un ADMIN peut agir pour tout le monde ; un USER seulement pour son propre étudiant. */
    public boolean peutAgirPour(Long etudiantIdCible) {
        return admin || (etudiantId != null && etudiantId.equals(etudiantIdCible));
    }
}