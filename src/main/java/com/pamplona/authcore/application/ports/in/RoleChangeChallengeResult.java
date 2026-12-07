package com.pamplona.authcore.application.ports.in;

/**
 * Resultado de solicitar un reto de cambio de rol: correo enmascarado del
 * administrador y minutos de vigencia del codigo. Nunca expone el correo completo.
 */
public record RoleChangeChallengeResult(String maskedEmail, int expiresInMinutes) {
}
