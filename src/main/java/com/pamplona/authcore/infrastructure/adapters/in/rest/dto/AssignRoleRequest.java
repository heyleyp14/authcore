package com.pamplona.authcore.infrastructure.adapters.in.rest.dto;

import com.pamplona.authcore.domain.Role;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;

public record AssignRoleRequest(
        @NotNull(message = "role es obligatorio") Role role,
        @NotBlank(message = "code es obligatorio")
        @Pattern(regexp = "\\d{6}", message = "code debe tener 6 dígitos") String code
) {}
