package com.bibliotech.model;

/** Exception métier : le livre, l'étudiant ou l'emprunt demandé n'existe pas (→ 404). */
public class RessourceIntrouvableException extends RuntimeException {

    private static final long serialVersionUID = 1L;

    public RessourceIntrouvableException(String message) {
        super(message);
    }
}