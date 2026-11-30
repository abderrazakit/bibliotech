package com.bibliotech.security;

import java.security.Principal;

/** Un rôle de l'utilisateur connecté ("USER" ou "ADMIN"), posé sur le Subject JAAS. */
public record RolePrincipal(String name) implements Principal {

    @Override
    public String getName() {
        return name;
    }
}