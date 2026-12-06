package com.pamplona.authcore.application.ports.in;

/**
 * Puerto de entrada: confirmar el correo de un usuario con su token.
 */
public interface VerifyEmailUseCase {
    void verifyEmail(String token);
}
