package com.pamplona.authcore.infrastructure.adapters.in.rest.dto;

public record RegisterResponse(Long id, String username, String imageUrl, boolean emailVerificationRequired) {}
