package com.bibliotech.api.dto;

import com.bibliotech.model.Emprunt;
import com.bibliotech.model.StatutEmprunt;

import java.time.LocalDate;

/** JSON renvoyé pour un emprunt : des ids et quelques libellés, jamais les entités complètes. */
public record EmpruntReadDTO(
        Long id, Long livreId, String livreTitre,
        Long etudiantId, String etudiantNumero,
        LocalDate dateEmprunt, LocalDate dateRetourPrevue,
        LocalDate dateRetourEffective, String statut) {

    /** L'emprunt doit avoir son livre et son étudiant chargés (JOIN FETCH dans le repository). */
    public static EmpruntReadDTO from(Emprunt e) {
        // EN_RETARD n'est jamais stocké en base : on le déduit des dates
        String statut = e.statutMetier() instanceof StatutEmprunt.EnRetard
                ? "EN_RETARD"
                : e.getStatut().name();
        return new EmpruntReadDTO(
                e.getId(),
                e.getLivre().getId(),    e.getLivre().getTitre(),
                e.getEtudiant().getId(), e.getEtudiant().getNumeroEtudiant(),
                e.getDateEmprunt(), e.getDateRetourPrevue(),
                e.getDateRetourEffective(), statut);
    }
}