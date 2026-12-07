package com.pamplona.authcore.infrastructure.adapters.in.rest.dto;

import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

/**
 * Alta de usuario desde el panel de administracion.
 * A diferencia del registro publico, el correo es opcional: sin correo la cuenta
 * queda verificada y puede iniciar sesion de inmediato.
 */
public record AdminCreateUserRequest(
        @NotBlank(message = "username es obligatorio")
        @Size(min = 3, max = 50, message = "username debe tener entre 3 y 50 caracteres")
        @Pattern(regexp = "^\\S+$", message = "username no debe contener espacios") String username,
        @NotBlank(message = "password es obligatorio")
        @Size(min = 8, message = "password debe tener al menos 8 caracteres") String password,
        @Email(message = "email debe ser una dirección válida")
        @Size(max = 254, message = "email no puede superar los 254 caracteres") String email,
        @Size(max = 512, message = "imageUrl no puede superar los 512 caracteres")
        @Pattern(regexp = "^https?://.+$", message = "imageUrl debe ser una URL http(s) válida")
        String imageUrl
) {}
