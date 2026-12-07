package com.pamplona.authcore.application.service;

import com.pamplona.authcore.application.exception.EmailAlreadyExistsException;
import com.pamplona.authcore.application.exception.EmailNotVerifiedException;
import com.pamplona.authcore.application.exception.UserAlreadyExistsException;
import com.pamplona.authcore.application.ports.out.EmailSenderPort;
import com.pamplona.authcore.application.ports.out.ImageStoragePort;
import com.pamplona.authcore.application.ports.out.PasswordHasherPort;
import com.pamplona.authcore.application.ports.out.TokenProviderPort;
import com.pamplona.authcore.application.ports.out.UserRepositoryPort;
import com.pamplona.authcore.application.ports.out.RoleChangeChallengeRepositoryPort;
import com.pamplona.authcore.domain.Role;
import com.pamplona.authcore.domain.User;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;

import java.util.Optional;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

class AuthServiceRegisterTest {

    private UserRepositoryPort users;
    private PasswordHasherPort hasher;
    private TokenProviderPort tokens;
    private EmailSenderPort emailSender;
    private AuthService service;

    @BeforeEach
    void setUp() {
        users = mock(UserRepositoryPort.class);
        hasher = mock(PasswordHasherPort.class);
        tokens = mock(TokenProviderPort.class);
        emailSender = mock(EmailSenderPort.class);
        service = new AuthService(users, hasher, tokens, mock(ImageStoragePort.class), emailSender,
                mock(RoleChangeChallengeRepositoryPort.class));
    }

    @Test
    void registraConUsernameRecortadoYPasswordValida() {
        when(users.findByUsername("cajero2")).thenReturn(Optional.empty());
        when(hasher.hash("Clave2026x")).thenReturn("hash");
        when(users.save(any(User.class))).thenAnswer(invocation -> invocation.getArgument(0));

        User created = service.register("  cajero2  ", "Clave2026x", null, "  ");

        assertEquals("cajero2", created.getUsername());
        assertEquals("hash", created.getPasswordHash());
        assertEquals(Set.of(Role.USER), created.getRoles());
        assertNull(created.getImageUrl());
        assertEquals(true, created.isEmailVerified());
        verify(users).save(created);
        verifyNoInteractions(emailSender);
    }

    @Test
    void registraConCorreoPendienteYEnviaEnlace() {
        when(users.findByUsername("cajero2")).thenReturn(Optional.empty());
        when(users.findByEmail("cajero2@example.com")).thenReturn(Optional.empty());
        when(hasher.hash("Clave2026x")).thenReturn("hash");
        when(users.save(any(User.class))).thenAnswer(invocation -> invocation.getArgument(0));

        User created = service.register("cajero2", "Clave2026x", "  Cajero2@Example.com ", null);

        assertEquals("cajero2@example.com", created.getEmail());
        assertFalse(created.isEmailVerified());
        assertTrue(created.needsEmailVerification());
        assertNotNull(created.getVerificationTokenHash());
        assertNotNull(created.getVerificationTokenExpiresAt());
        verify(emailSender).sendVerificationEmail(eq("cajero2@example.com"), eq("cajero2"), anyString());
    }

    @Test
    void rechazaUnCorreoDuplicado() {
        when(users.findByUsername("cajero2")).thenReturn(Optional.empty());
        when(users.findByEmail("cajero2@example.com"))
                .thenReturn(Optional.of(new User(1L, "otro", "hash", Set.of(Role.USER), null,
                        "cajero2@example.com", true, null, null)));

        assertThrows(EmailAlreadyExistsException.class,
                () -> service.register("cajero2", "Clave2026x", "cajero2@example.com", null));
        verify(users, never()).save(any(User.class));
    }

    @Test
    void bloqueaElLoginSiElCorreoNoEstaVerificado() {
        User pendiente = new User(1L, "cajero2", "hash", Set.of(Role.USER), null,
                "cajero2@example.com", false, null, null);
        when(users.findByUsername("cajero2")).thenReturn(Optional.of(pendiente));
        when(hasher.matches("Clave2026x", "hash")).thenReturn(true);

        assertThrows(EmailNotVerifiedException.class,
                () -> service.login("cajero2", "Clave2026x"));
        verifyNoInteractions(tokens);
    }

    @Test
    void permiteElLoginSinCorreo() {
        User existente = new User(1L, "admin", "hash", Set.of(Role.ADMIN), null);
        when(users.findByUsername("admin")).thenReturn(Optional.of(existente));
        when(hasher.matches("admin123", "hash")).thenReturn(true);
        when(tokens.generateToken(existente)).thenReturn("jwt");

        assertEquals("jwt", service.login("admin", "admin123"));
    }

    @Test
    void verificaElCorreoConElTokenEnviado() {
        when(users.findByUsername("cajero2")).thenReturn(Optional.empty());
        when(users.findByEmail("cajero2@example.com")).thenReturn(Optional.empty());
        when(hasher.hash("Clave2026x")).thenReturn("hash");
        when(users.save(any(User.class))).thenAnswer(invocation -> invocation.getArgument(0));

        User created = service.register("cajero2", "Clave2026x", "cajero2@example.com", null);
        ArgumentCaptor<String> token = ArgumentCaptor.forClass(String.class);
        verify(emailSender).sendVerificationEmail(anyString(), anyString(), token.capture());
        when(users.findByVerificationTokenHash(anyString())).thenReturn(Optional.of(created));

        service.verifyEmail(token.getValue());

        assertTrue(created.isEmailVerified());
        assertNull(created.getVerificationTokenHash());
        assertNull(created.getVerificationTokenExpiresAt());
        verify(users, org.mockito.Mockito.times(2)).save(created);
    }

    @Test
    void rechazaUnaPasswordCorta() {
        assertThrows(IllegalArgumentException.class,
                () -> service.register("cajero2", "Abc1234", null, null));
        verifyNoInteractions(users, hasher);
    }

    @Test
    void rechazaUnaPasswordSinNumeros() {
        IllegalArgumentException ex = assertThrows(IllegalArgumentException.class,
                () -> service.register("cajero2", "sololetras", null, null));
        assertEquals("La contraseña debe tener al menos 8 caracteres, con letras y números", ex.getMessage());
        verifyNoInteractions(users, hasher);
    }

    @Test
    void rechazaUnaPasswordSinLetras() {
        assertThrows(IllegalArgumentException.class,
                () -> service.register("cajero2", "12345678", null, null));
        verifyNoInteractions(users, hasher);
    }

    @Test
    void rechazaUnUsernameCorto() {
        assertThrows(IllegalArgumentException.class,
                () -> service.register("ab", "Clave2026x", null, null));
        verifyNoInteractions(users, hasher);
    }

    @Test
    void rechazaUnUsernameConEspaciosInternos() {
        assertThrows(IllegalArgumentException.class,
                () -> service.register("cajero 2", "Clave2026x", null, null));
        verifyNoInteractions(users, hasher);
    }

    @Test
    void rechazaUnUsernameDuplicado() {
        when(users.findByUsername("cajero2"))
                .thenReturn(Optional.of(new User(1L, "cajero2", "hash", Set.of(Role.USER), null)));

        assertThrows(UserAlreadyExistsException.class,
                () -> service.register("cajero2", "Clave2026x", null, null));
        verify(users, never()).save(any(User.class));
    }
}
