package com.pamplona.authcore.application.exception;

/**
 * El envio del codigo por correo fallo; el reto no debe quedar valido.
 */
public class EmailDeliveryException extends RuntimeException {
    public EmailDeliveryException(String message, Throwable cause) {
        super(message, cause);
    }
}
