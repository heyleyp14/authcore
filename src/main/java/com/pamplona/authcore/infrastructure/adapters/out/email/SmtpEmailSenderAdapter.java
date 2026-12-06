package com.pamplona.authcore.infrastructure.adapters.out.email;

import com.pamplona.authcore.application.ports.out.EmailSenderPort;
import jakarta.mail.MessagingException;
import jakarta.mail.internet.MimeMessage;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.mail.javamail.JavaMailSender;
import org.springframework.mail.javamail.MimeMessageHelper;
import org.springframework.stereotype.Component;

import java.net.URLEncoder;
import java.nio.charset.StandardCharsets;

/**
 * Adaptador de salida: envia el correo de verificacion por SMTP.
 * La contrasena de aplicacion llega por variables de entorno y nunca se registra.
 */
@Component
public class SmtpEmailSenderAdapter implements EmailSenderPort {

    private final JavaMailSender mailSender;
    private final String from;
    private final String verificationUrl;

    public SmtpEmailSenderAdapter(JavaMailSender mailSender,
                                  @Value("${authcore.mail.from:no-reply@localhost}") String from,
                                  @Value("${authcore.mail.verification-url:http://localhost:8080/verificar-correo}")
                                  String verificationUrl) {
        this.mailSender = mailSender;
        this.from = from;
        this.verificationUrl = verificationUrl;
    }

    @Override
    public void sendVerificationEmail(String to, String username, String token) {
        String link = verificationUrl + (verificationUrl.contains("?") ? "&" : "?")
                + "token=" + URLEncoder.encode(token, StandardCharsets.UTF_8);
        MimeMessage message = mailSender.createMimeMessage();
        try {
            MimeMessageHelper helper = new MimeMessageHelper(message, false, StandardCharsets.UTF_8.name());
            helper.setFrom(from);
            helper.setTo(to);
            helper.setSubject("Verifica tu cuenta de Ferretería Ambiente Murano");
            helper.setText("""
                    Hola %s:

                    Gracias por crear tu cuenta. Para activarla, abre este enlace:

                    %s

                    El enlace vence en 24 horas. Si no solicitaste esta cuenta, ignora este mensaje.
                    """.formatted(username, link));
        } catch (MessagingException ex) {
            throw new IllegalStateException("No se pudo preparar el correo de verificación", ex);
        }
        mailSender.send(message);
    }
}
