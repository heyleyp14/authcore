package com.pamplona.authcore.application.ports.in;

/**
 * Puerto de entrada: reenviar el enlace de verificacion.
 */
public interface ResendVerificationUseCase {
    void resendVerification(String username);
}
