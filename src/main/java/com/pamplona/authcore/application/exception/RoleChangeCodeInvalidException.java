package com.pamplona.authcore.application.exception;

/**
 * El codigo de confirmacion no coincide, expiro o el reto ya fue usado.
 */
public class RoleChangeCodeInvalidException extends RuntimeException {
    public RoleChangeCodeInvalidException() {
        super("El código de verificación no es válido, expiró o ya fue usado");
    }
}
