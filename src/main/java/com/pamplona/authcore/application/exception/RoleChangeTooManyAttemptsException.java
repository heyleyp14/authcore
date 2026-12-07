package com.pamplona.authcore.application.exception;

/**
 * Se agotaron los intentos permitidos para un reto de cambio de rol.
 */
public class RoleChangeTooManyAttemptsException extends RuntimeException {
    public RoleChangeTooManyAttemptsException() {
        super("Se superó el número máximo de intentos para este código. Solicita uno nuevo.");
    }
}
