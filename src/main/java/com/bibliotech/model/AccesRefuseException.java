package com.bibliotech.model;

/**
 * Exception métier : l'utilisateur est connecté, mais n'a pas le droit de faire cette action
 * (emprunter pour un autre, modifier le catalogue sans être ADMIN...). → 403
 * C'est notre propre exception : le service ne dépend pas de JAX-RS (ForbiddenException).
 */
public class AccesRefuseException extends RuntimeException {

    private static final long serialVersionUID = 1L;

    public AccesRefuseException(String message) {
        super(message);
    }
}