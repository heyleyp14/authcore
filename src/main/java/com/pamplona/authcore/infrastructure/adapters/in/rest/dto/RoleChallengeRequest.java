package com.pamplona.authcore.infrastructure.adapters.in.rest.dto;

import jakarta.validation.constraints.NotBlank;

public record RoleChallengeRequest(
        @NotBlank(message = "password es obligatorio") String password
) {}
