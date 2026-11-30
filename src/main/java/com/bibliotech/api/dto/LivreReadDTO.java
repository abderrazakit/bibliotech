package com.bibliotech.api.dto;

import com.bibliotech.model.Livre;

/** JSON renvoyé pour un livre. Ne contient que ce que le client a le droit de voir. */
public record LivreReadDTO(
        Long id, String titre, String auteur, int anneePublication,
        int exemplairesTotal, int exemplairesDisponibles) {

    public static LivreReadDTO from(Livre l) {
        return new LivreReadDTO(
                l.getId(), l.getTitre(), l.getAuteur(),
                l.getAnneePublication(),
                l.getExemplairesTotal(),
                l.getExemplairesDisponibles());
    }
}