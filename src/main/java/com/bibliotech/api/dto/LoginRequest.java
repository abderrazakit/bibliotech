package com.bibliotech.api.dto;

import jakarta.validation.constraints.NotBlank;

/** JSON reçu par POST /api/login. */
public record LoginRequest(
        @NotBlank String login,
        @NotBlank String password) {}