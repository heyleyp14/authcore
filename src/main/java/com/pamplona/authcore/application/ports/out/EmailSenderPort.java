package com.pamplona.authcore.application.ports.out;

/**
 * Puerto de salida: envio de correos de verificacion.
 */
public interface EmailSenderPort {
    void sendVerificationEmail(String to, String username, String token);
}
