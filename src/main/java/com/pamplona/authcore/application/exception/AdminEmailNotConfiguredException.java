package com.pamplona.authcore.application.exception;

/**
 * El administrador autenticado no tiene un correo verificado configurado, por
 * lo que no puede recibir el codigo de confirmacion del cambio de rol.
 */
public class AdminEmailNotConfiguredException extends RuntimeException {
    public AdminEmailNotConfiguredException() {
        super("El administrador autenticado no tiene un correo verificado configurado. "
                + "Configura ADMIN_EMAIL para poder asignar roles.");
    }
}
