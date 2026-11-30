package com.bibliotech.api.dto;

import com.bibliotech.model.Livre;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

/** JSON reçu pour créer un livre (POST /api/livres). Pas d'id : c'est la base qui le donne. */
public record LivreCreateDTO(
        @NotBlank @Size(max = 255) String titre,
        @NotBlank @Size(max = 255) String auteur,
        @Min(1500) @Max(2100)      int    anneePublication,
        @Min(0)                    int    exemplairesTotal) {

    /** Conversion DTO → entité, avec le Builder (tous les exemplaires sont disponibles). */
    public Livre versEntite() {
        return Livre.builder()
                .titre(titre)
                .auteur(auteur)
                .anneePublication(anneePublication)
                .exemplairesTotal(exemplairesTotal)
                .build();
    }
}