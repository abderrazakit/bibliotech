package com.bibliotech.security;

import java.io.Serializable;
import java.security.Principal;
import java.util.Objects;

/**
 * "Qui est connecté" : posé sur le Subject JAAS après une connexion réussie.
 * etudiantId est null pour un bibliothécaire (compte ADMIN sans étudiant).
 */
public final class UserPrincipal implements Principal, Serializable {

    private static final long serialVersionUID = 1L;

    private final String login;
    private final Long utilisateurId;
    private final Long etudiantId;

    public UserPrincipal(String login, Long utilisateurId, Long etudiantId) {
        this.login = login;
        this.utilisateurId = utilisateurId;
        this.etudiantId = etudiantId;
    }

    @Override
    public String getName() {
        return login;
    }

    public Long getUtilisateurId() {
        return utilisateurId;
    }

    public Long getEtudiantId() {
        return etudiantId;
    }

    @Override
    public boolean equals(Object o) {
        return o instanceof UserPrincipal autre
                && login.equals(autre.login)
                && Objects.equals(utilisateurId, autre.utilisateurId);
    }

    @Override
    public int hashCode() {
        return Objects.hash(login, utilisateurId);
    }

    @Override
    public String toString() {
        return "UserPrincipal[" + login + "]";
    }
}