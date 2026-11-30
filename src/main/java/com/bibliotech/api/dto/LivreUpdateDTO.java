package com.bibliotech.api.dto;

import com.bibliotech.model.Livre;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

/** JSON reçu pour remplacer un livre en entier (PUT /api/livres/{id}) : tous les champs sont obligatoires. */
public record LivreUpdateDTO(
        @NotBlank @Size(max = 255) String titre,
        @NotBlank @Size(max = 255) String auteur,
        @Min(1500) @Max(2100)      int    anneePublication,
        @Min(0)                    int    exemplairesTotal,
        @Min(0)                    int    exemplairesDisponibles) {

    public Livre versEntite() {
        return Livre.builder()
                .titre(titre)
                .auteur(auteur)
                .anneePublication(anneePublication)
                .exemplairesTotal(exemplairesTotal)
                .exemplairesDisponibles(exemplairesDisponibles)
                .build();
    }
}