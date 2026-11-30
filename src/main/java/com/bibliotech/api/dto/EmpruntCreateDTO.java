package com.bibliotech.api.dto;

import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotNull;

/** JSON reçu pour emprunter un livre (POST /api/emprunts). */
public record EmpruntCreateDTO(
        @NotNull            Long livreId,
        @NotNull            Long etudiantId,
        @Min(1) @Max(60)    int  dureeJours) {}