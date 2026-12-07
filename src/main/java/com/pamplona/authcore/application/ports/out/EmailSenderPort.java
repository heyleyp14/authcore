package com.pamplona.authcore.application.ports.out;

/**
 * Puerto de salida: envio de correos de verificacion y de codigos de seguridad.
 */
public interface EmailSenderPort {
    void sendVerificationEmail(String to, String username, String token);

    /**
     * Envia un codigo de un solo uso para confirmar un cambio de rol sensible.
     * El codigo va visible en el cuerpo; el reto solo guarda su hash.
     */
    void sendRoleChangeCode(String to, String adminUsername, String targetUsername, String code, int minutes);
}
