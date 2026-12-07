package com.pamplona.authcore.infrastructure.adapters.out.email;

import jakarta.mail.Multipart;
import jakarta.mail.Part;
import jakarta.mail.Session;
import jakarta.mail.internet.InternetAddress;
import jakarta.mail.internet.MimeMessage;
import org.junit.jupiter.api.Test;
import org.springframework.mail.javamail.JavaMailSenderImpl;

import java.util.ArrayList;
import java.util.List;
import java.util.Properties;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

class SmtpEmailSenderAdapterTest {

    private static final String LINK_BASE = "http://localhost:8080/verificar-correo";

    private final CapturingMailSender mailSender = new CapturingMailSender();
    private final SmtpEmailSenderAdapter adapter =
            new SmtpEmailSenderAdapter(mailSender, "no-reply@murano.test", LINK_BASE);

    @Test
    void enviaHtmlConLogoIncrustadoYEnlaceDeVerificacion() throws Exception {
        adapter.sendVerificationEmail("vendedor1@example.com", "vendedor1", "abc-123");
        MimeMessage message = mailSender.sent();
        List<Part> parts = leafParts(message);
        String link = LINK_BASE + "?token=abc-123";

        assertEquals("Verifica tu cuenta de Ferretería Ambiente Murano", message.getSubject());
        InternetAddress from = (InternetAddress) message.getFrom()[0];
        assertEquals("no-reply@murano.test", from.getAddress());
        assertEquals("Ferretería Ambiente Murano", from.getPersonal());

        Part html = firstOfType(parts, "text/html");
        assertNotNull(html, "el correo debe incluir una parte HTML");
        String htmlText = html.getContent().toString();
        assertTrue(htmlText.contains("cid:logo@murano3d"), "el HTML debe referenciar el logo incrustado");
        assertTrue(htmlText.contains("Verificar mi correo"), "el HTML debe incluir el botón de verificación");
        assertTrue(htmlText.contains(link), "el HTML debe incluir el enlace con el token");

        Part plain = firstOfType(parts, "text/plain");
        assertNotNull(plain, "el correo debe conservar la alternativa de texto plano");
        assertTrue(plain.getContent().toString().contains(link));

        Part logo = firstOfType(parts, "image/png");
        assertNotNull(logo, "el logo debe viajar incrustado como imagen");
        assertEquals("<logo@murano3d>", logo.getHeader("Content-ID")[0]);
    }

    @Test
    void escapaElNombreDeUsuarioEnElHtml() throws Exception {
        adapter.sendVerificationEmail("vendedor1@example.com", "pepe<script>", "abc-123");

        Part html = firstOfType(leafParts(mailSender.sent()), "text/html");
        assertNotNull(html);
        String htmlText = html.getContent().toString();
        assertTrue(htmlText.contains("pepe&lt;script&gt;"));
        assertFalse(htmlText.contains("pepe<script>"));
    }

    @Test
    void noInterpretaMarcadoresDentroDelNombreDeUsuario() throws Exception {
        adapter.sendVerificationEmail("vendedor1@example.com", "{{link}}", "abc-123");

        Part html = firstOfType(leafParts(mailSender.sent()), "text/html");
        assertNotNull(html);
        assertTrue(html.getContent().toString().contains("Hola, <strong>{{link}}</strong>"));
    }

    @Test
    void enviaElCodigoDeRolEnHtmlConLogo() throws Exception {
        adapter.sendRoleChangeCode("admin@example.com", "admin", "vendedor1", "482913", 10);
        MimeMessage message = mailSender.sent();
        List<Part> parts = leafParts(message);

        assertEquals("Código de seguridad para asignar rol ADMIN", message.getSubject());
        InternetAddress from = (InternetAddress) message.getFrom()[0];
        assertEquals("Ferretería Ambiente Murano", from.getPersonal());

        Part html = firstOfType(parts, "text/html");
        assertNotNull(html, "el correo de rol debe incluir una parte HTML");
        String htmlText = html.getContent().toString();
        assertTrue(htmlText.contains("482913"));
        assertTrue(htmlText.contains("admin"));
        assertTrue(htmlText.contains("vendedor1"));
        assertTrue(htmlText.contains("10 minutos"));
        assertTrue(htmlText.contains("cid:logo@murano3d"));
        assertFalse(htmlText.contains("Verificar mi correo"), "el correo de rol no lleva botón de verificación");
        assertFalse(htmlText.contains("{{"));

        Part plain = firstOfType(parts, "text/plain");
        assertNotNull(plain, "el correo de rol debe conservar la alternativa de texto plano");
        assertTrue(plain.getContent().toString().contains("482913"));

        assertNotNull(firstOfType(parts, "image/png"), "el logo debe viajar incrustado como imagen");
    }

    @Test
    void escapaLosUsuariosEnElCorreoDeRol() throws Exception {
        adapter.sendRoleChangeCode("admin@example.com", "admin<b>", "{{code}}", "482913", 10);

        Part html = firstOfType(leafParts(mailSender.sent()), "text/html");
        assertNotNull(html);
        String htmlText = html.getContent().toString();
        assertTrue(htmlText.contains("admin&lt;b&gt;"));
        assertFalse(htmlText.contains("admin<b>"));
        assertTrue(htmlText.contains("<strong>{{code}}</strong>"), "los marcadores del valor no se reinterpretan");
    }

    @Test
    void conservaElSeparadorCuandoLaUrlYaTraeParametros() throws Exception {
        SmtpEmailSenderAdapter conParametros = new SmtpEmailSenderAdapter(
                mailSender, "no-reply@murano.test", LINK_BASE + "?lang=es");
        conParametros.sendVerificationEmail("vendedor1@example.com", "vendedor1", "abc-123");

        List<Part> parts = leafParts(mailSender.sent());
        Part html = firstOfType(parts, "text/html");
        assertNotNull(html);
        assertTrue(html.getContent().toString().contains(LINK_BASE + "?lang=es&amp;token=abc-123"));

        Part plain = firstOfType(parts, "text/plain");
        assertNotNull(plain);
        assertTrue(plain.getContent().toString().contains(LINK_BASE + "?lang=es&token=abc-123"));
    }

    private static List<Part> leafParts(Part part) throws Exception {
        List<Part> parts = new ArrayList<>();
        collectLeafParts(part, parts);
        return parts;
    }

    private static void collectLeafParts(Part part, List<Part> parts) throws Exception {
        if (part.isMimeType("multipart/*")) {
            Multipart multipart = (Multipart) part.getContent();
            for (int i = 0; i < multipart.getCount(); i++) {
                collectLeafParts(multipart.getBodyPart(i), parts);
            }
        } else {
            parts.add(part);
        }
    }

    private static Part firstOfType(List<Part> parts, String mimeType) throws Exception {
        return parts.stream()
                .filter(part -> {
                    try {
                        return part.isMimeType(mimeType);
                    } catch (Exception ex) {
                        return false;
                    }
                })
                .findFirst()
                .orElse(null);
    }

    private static final class CapturingMailSender extends JavaMailSenderImpl {

        private MimeMessage message;

        @Override
        public MimeMessage createMimeMessage() {
            return new MimeMessage(Session.getInstance(new Properties()));
        }

        @Override
        public void send(MimeMessage mimeMessage) {
            this.message = mimeMessage;
        }

        MimeMessage sent() throws Exception {
            assertNotNull(message, "no se envió ningún mensaje");
            message.saveChanges();
            return message;
        }
    }
}
