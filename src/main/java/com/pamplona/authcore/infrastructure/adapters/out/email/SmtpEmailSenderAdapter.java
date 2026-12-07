package com.pamplona.authcore.infrastructure.adapters.out.email;

import com.pamplona.authcore.application.ports.out.EmailSenderPort;
import jakarta.mail.MessagingException;
import jakarta.mail.internet.MimeMessage;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.core.io.ClassPathResource;
import org.springframework.core.io.Resource;
import org.springframework.mail.javamail.JavaMailSender;
import org.springframework.mail.javamail.MimeMessageHelper;
import org.springframework.stereotype.Component;
import org.springframework.util.StreamUtils;
import org.springframework.web.util.HtmlUtils;

import java.io.IOException;
import java.io.InputStream;
import java.io.UnsupportedEncodingException;
import java.net.URLEncoder;
import java.nio.charset.StandardCharsets;
import java.util.Map;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Adaptador de salida: envia los correos de verificacion y de codigo de seguridad por SMTP.
 * La contrasena de aplicacion llega por variables de entorno y nunca se registra.
 */
@Component
public class SmtpEmailSenderAdapter implements EmailSenderPort {

    private static final String FROM_NAME = "Ferretería Ambiente Murano";
    private static final String VERIFICATION_TEMPLATE_PATH = "email/verification.html";
    private static final String ROLE_CHANGE_TEMPLATE_PATH = "email/role-change.html";
    private static final String LOGO_PATH = "email/logo-murano.png";
    private static final String LOGO_CONTENT_ID = "logo@murano3d";
    private static final Pattern PLACEHOLDER_PATTERN = Pattern.compile("\\{\\{(\\w+)}}");

    private final JavaMailSender mailSender;
    private final String from;
    private final String verificationUrl;
    private final String verificationTemplate;
    private final String roleChangeTemplate;
    private final Resource logo;

    public SmtpEmailSenderAdapter(JavaMailSender mailSender,
                                  @Value("${authcore.mail.from:no-reply@localhost}") String from,
                                  @Value("${authcore.mail.verification-url:http://localhost:8080/verificar-correo}")
                                  String verificationUrl) {
        this.mailSender = mailSender;
        this.from = from;
        this.verificationUrl = verificationUrl;
        this.verificationTemplate = loadTemplate(VERIFICATION_TEMPLATE_PATH);
        this.roleChangeTemplate = loadTemplate(ROLE_CHANGE_TEMPLATE_PATH);
        this.logo = new ClassPathResource(LOGO_PATH);
    }

    @Override
    public void sendVerificationEmail(String to, String username, String token) {
        String link = verificationUrl + (verificationUrl.contains("?") ? "&" : "?")
                + "token=" + URLEncoder.encode(token, StandardCharsets.UTF_8);
        String safeUsername = username == null ? "" : username;
        String html = render(verificationTemplate, Map.of("username", safeUsername, "link", link));
        MimeMessage message = mailSender.createMimeMessage();
        try {
            MimeMessageHelper helper = new MimeMessageHelper(message, true, StandardCharsets.UTF_8.name());
            helper.setFrom(from, FROM_NAME);
            helper.setTo(to);
            helper.setSubject("Verifica tu cuenta de Ferretería Ambiente Murano");
            helper.setText(plainVerificationText(safeUsername, link), html);
            helper.addInline(LOGO_CONTENT_ID, logo, "image/png");
        } catch (MessagingException | UnsupportedEncodingException ex) {
            throw new IllegalStateException("No se pudo preparar el correo de verificación", ex);
        }
        mailSender.send(message);
    }

    @Override
    public void sendRoleChangeCode(String to, String adminUsername, String targetUsername, String code, int minutes) {
        String safeAdmin = adminUsername == null ? "" : adminUsername;
        String safeTarget = targetUsername == null ? "" : targetUsername;
        String safeCode = code == null ? "" : code;
        String html = render(roleChangeTemplate, Map.of(
                "adminUsername", safeAdmin,
                "targetUsername", safeTarget,
                "code", safeCode,
                "minutes", Integer.toString(minutes)));
        MimeMessage message = mailSender.createMimeMessage();
        try {
            MimeMessageHelper helper = new MimeMessageHelper(message, true, StandardCharsets.UTF_8.name());
            helper.setFrom(from, FROM_NAME);
            helper.setTo(to);
            helper.setSubject("Código de seguridad para asignar rol ADMIN");
            helper.setText(plainRoleChangeText(safeAdmin, safeTarget, safeCode, minutes), html);
            helper.addInline(LOGO_CONTENT_ID, logo, "image/png");
        } catch (MessagingException | UnsupportedEncodingException ex) {
            throw new IllegalStateException("No se pudo preparar el correo del código de verificación", ex);
        }
        mailSender.send(message);
    }

    /**
     * Sustituye los marcadores en una sola pasada para que un valor no pueda inyectar
     * marcadores adicionales en la plantilla. Todos los valores se escapan como HTML.
     */
    private String render(String template, Map<String, String> values) {
        Matcher matcher = PLACEHOLDER_PATTERN.matcher(template);
        StringBuilder html = new StringBuilder(template.length());
        while (matcher.find()) {
            String key = matcher.group(1);
            String value = values.get(key);
            if (value == null) {
                throw new IllegalStateException("Marcador sin valor en la plantilla de correo: " + key);
            }
            matcher.appendReplacement(html, Matcher.quoteReplacement(HtmlUtils.htmlEscape(value)));
        }
        matcher.appendTail(html);
        return html.toString();
    }

    private static String plainVerificationText(String username, String link) {
        return """
                Hola %s:

                Tu cuenta en Ferretería Ambiente Murano está casi lista. Confirma que este correo es tuyo para poder iniciar sesión.

                Abre este enlace para activar tu cuenta:

                %s

                El enlace vence en 24 horas. Si no creaste esta cuenta, ignora este mensaje.
                """.formatted(username, link);
    }

    private static String plainRoleChangeText(String adminUsername, String targetUsername, String code, int minutes) {
        return """
                Hola %s:

                Recibimos una solicitud para asignar el rol ADMIN al usuario %s.

                Tu código de verificación es:

                %s

                El código vence en %d minutos y solo se puede usar una vez. Si no solicitaste este cambio, ignora este mensaje.
                """.formatted(adminUsername, targetUsername, code, minutes);
    }

    private static String loadTemplate(String path) {
        try (InputStream in = new ClassPathResource(path).getInputStream()) {
            return StreamUtils.copyToString(in, StandardCharsets.UTF_8);
        } catch (IOException ex) {
            throw new IllegalStateException("No se pudo cargar la plantilla de correo: " + path, ex);
        }
    }
}
