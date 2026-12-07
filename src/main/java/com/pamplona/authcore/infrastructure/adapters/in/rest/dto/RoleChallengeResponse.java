package com.pamplona.authcore.infrastructure.adapters.in.rest.dto;

/**
 * Respuesta al solicitar un reto de cambio de rol. El correo del administrador
 * viaja enmascarado y se indica cuantos minutos dura el codigo.
 */
public record RoleChallengeResponse(String emailEnmascarado, int expiresInMinutes) {
}
