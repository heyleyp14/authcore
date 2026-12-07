package com.pamplona.authcore.application.exception;

/**
 * Se intento solicitar un nuevo codigo antes de que termine el enfriamiento.
 */
public class RoleChangeCooldownException extends RuntimeException {
    public RoleChangeCooldownException(long secondsRemaining) {
        super("Debes esperar " + secondsRemaining
                + " segundos antes de solicitar otro código de verificación");
    }
}
