package com.bibliotech.api.erreur;

import jakarta.validation.ConstraintViolation;
import jakarta.validation.ConstraintViolationException;
import jakarta.validation.ElementKind;
import jakarta.validation.Path;
import jakarta.ws.rs.core.Response;
import jakarta.ws.rs.ext.ExceptionMapper;
import jakarta.ws.rs.ext.Provider;

import java.util.Comparator;
import java.util.List;
import java.util.Map;

/**
 * Exercice 3.2 : un DTO refusé par Bean Validation (@Valid) → 400 avec le détail par champ.
 * Remplace le mapper par défaut de Jersey (qui répond en texte brut).
 */
@Provider
public class ConstraintViolationMapper implements ExceptionMapper<ConstraintViolationException> {

    @Override
    public Response toResponse(ConstraintViolationException ex) {
        List<Map<String, String>> violations = ex.getConstraintViolations().stream()
                .map(v -> Map.of("field", champ(v), "error", v.getMessage()))
                .sorted(Comparator.comparing(m -> m.get("field")))
                .toList();
        return ErreurApi.violations(violations);
    }

    /**
     * Jersey donne un chemin comme "create.arg0.titre" : on ne garde que "titre".
     * Si c'est le corps entier qui manque (@NotNull sur le paramètre), on renvoie "body".
     */
    private static String champ(ConstraintViolation<?> v) {
        String nom = "body";
        ElementKind type = null;
        for (Path.Node noeud : v.getPropertyPath()) {
            nom = noeud.getName();
            type = noeud.getKind();
        }
        return type == ElementKind.PARAMETER || nom == null ? "body" : nom;
    }
}