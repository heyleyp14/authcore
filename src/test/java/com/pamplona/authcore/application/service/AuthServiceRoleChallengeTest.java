package com.pamplona.authcore.application.service;

import com.pamplona.authcore.application.exception.AdminEmailNotConfiguredException;
import com.pamplona.authcore.application.exception.EmailDeliveryException;
import com.pamplona.authcore.application.exception.InvalidCredentialsException;
import com.pamplona.authcore.application.exception.RoleChangeCodeInvalidException;
import com.pamplona.authcore.application.exception.RoleChangeCooldownException;
import com.pamplona.authcore.application.exception.RoleChangeTooManyAttemptsException;
import com.pamplona.authcore.application.ports.in.RoleChangeChallengeResult;
import com.pamplona.authcore.application.ports.out.EmailSenderPort;
import com.pamplona.authcore.application.ports.out.ImageStoragePort;
import com.pamplona.authcore.application.ports.out.PasswordHasherPort;
import com.pamplona.authcore.application.ports.out.RoleChangeChallengeRepositoryPort;
import com.pamplona.authcore.application.ports.out.TokenProviderPort;
import com.pamplona.authcore.application.ports.out.UserRepositoryPort;
import com.pamplona.authcore.domain.Role;
import com.pamplona.authcore.domain.RoleChangeChallenge;
import com.pamplona.authcore.domain.User;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HexFormat;
import java.util.List;
import java.util.Optional;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

class AuthServiceRoleChallengeTest {

    private static final Long ACTOR_ID = 1L;
    private static final Long TARGET_ID = 2L;

    private UserRepositoryPort users;
    private PasswordHasherPort hasher;
    private EmailSenderPort emailSender;
    private InMemoryChallengeRepository challenges;
    private AuthService service;

    private User admin;
    private User target;

    @BeforeEach
    void setUp() {
        users = mock(UserRepositoryPort.class);
        hasher = mock(PasswordHasherPort.class);
        emailSender = mock(EmailSenderPort.class);
        challenges = new InMemoryChallengeRepository();
        service = new AuthService(users, hasher, mock(TokenProviderPort.class), mock(ImageStoragePort.class),
                emailSender, challenges);

        admin = new User(ACTOR_ID, "admin", "actorHash", Set.of(Role.ADMIN, Role.USER), null,
                "admin@example.com", true, null, null);
        target = new User(TARGET_ID, "cajero", "targetHash", Set.of(Role.USER), null);

        when(users.findByUsername("admin")).thenReturn(Optional.of(admin));
        when(users.findById(TARGET_ID)).thenReturn(Optional.of(target));
        when(users.save(any(User.class))).thenAnswer(invocation -> invocation.getArgument(0));
        when(hasher.matches("admin123", "actorHash")).thenReturn(true);
    }

    @Test
    void unaContrasenaIncorrectaNoEnviaNiCreaReto() {
        when(hasher.matches("mala", "actorHash")).thenReturn(false);

        assertThrows(InvalidCredentialsException.class,
                () -> service.requestRoleChange("admin", TARGET_ID, "mala"));

        verify(emailSender, never()).sendRoleChangeCode(anyString(), anyString(), anyString(), anyString(),
                anyInt());
        assertEquals(0, challenges.size());
    }

    @Test
    void unAdminSinCorreoNoPuedePedirReto() {
        User sinCorreo = new User(ACTOR_ID, "admin", "actorHash", Set.of(Role.ADMIN), null,
                null, true, null, null);
        when(users.findByUsername("admin")).thenReturn(Optional.of(sinCorreo));

        assertThrows(AdminEmailNotConfiguredException.class,
                () -> service.requestRoleChange("admin", TARGET_ID, "admin123"));

        verify(emailSender, never()).sendRoleChangeCode(anyString(), anyString(), anyString(), anyString(),
                anyInt());
        assertEquals(0, challenges.size());
    }

    @Test
    void elCodigoCorrectoAsignaElRolYConsumeElReto() {
        RoleChangeChallengeResult result = service.requestRoleChange("admin", TARGET_ID, "admin123");

        ArgumentCaptor<String> codeCaptor = ArgumentCaptor.forClass(String.class);
        verify(emailSender).sendRoleChangeCode(eq("admin@example.com"), eq("admin"), eq("cajero"),
                codeCaptor.capture(), eq(10));
        String code = codeCaptor.getValue();

        assertEquals("a***@e***.com", result.maskedEmail());
        assertEquals(10, result.expiresInMinutes());

        service.assignRole("admin", TARGET_ID, Role.ADMIN, code);

        assertTrue(target.hasRole(Role.ADMIN));
        RoleChangeChallenge used = challenges.findLatestByActorIdAndTargetId(ACTOR_ID, TARGET_ID).orElseThrow();
        assertTrue(used.isUsed());
        verify(users).save(target);
    }

    @Test
    void unCodigoIncorrectoIncrementaIntentosYNoAsigna() {
        seedChallenge("123456", Instant.now().plus(10, ChronoUnit.MINUTES), 0);

        assertThrows(RoleChangeCodeInvalidException.class,
                () -> service.assignRole("admin", TARGET_ID, Role.ADMIN, "000000"));

        RoleChangeChallenge stored = challenges.findLatestUnusedByActorIdAndTargetId(ACTOR_ID, TARGET_ID)
                .orElseThrow();
        assertEquals(1, stored.getAttempts());
        assertFalse(stored.isUsed());
        assertFalse(target.hasRole(Role.ADMIN));
        verify(users, never()).save(target);
    }

    @Test
    void unRetoExpiradoNoPermiteAsignar() {
        seedChallenge("123456", Instant.now().minus(1, ChronoUnit.MINUTES), 0);

        assertThrows(RoleChangeCodeInvalidException.class,
                () -> service.assignRole("admin", TARGET_ID, Role.ADMIN, "123456"));

        assertFalse(target.hasRole(Role.ADMIN));
        verify(users, never()).save(target);
    }

    @Test
    void elMaximoDeIntentosRespondeDemasiadasSolicitudes() {
        seedChallenge("123456", Instant.now().plus(10, ChronoUnit.MINUTES), RoleChangeChallenge.MAX_ATTEMPTS);

        assertThrows(RoleChangeTooManyAttemptsException.class,
                () -> service.assignRole("admin", TARGET_ID, Role.ADMIN, "123456"));

        assertFalse(target.hasRole(Role.ADMIN));
    }

    @Test
    void respetaElEnfriamientoEntreEnvios() {
        service.requestRoleChange("admin", TARGET_ID, "admin123");

        assertThrows(RoleChangeCooldownException.class,
                () -> service.requestRoleChange("admin", TARGET_ID, "admin123"));

        verify(emailSender, times(1)).sendRoleChangeCode(anyString(), anyString(), anyString(), anyString(),
                anyInt());
    }

    @Test
    void siFallaElEnvioNoQuedaUnRetoValido() {
        doThrow(new RuntimeException("SMTP caido")).when(emailSender)
                .sendRoleChangeCode(anyString(), anyString(), anyString(), anyString(), anyInt());

        assertThrows(EmailDeliveryException.class,
                () -> service.requestRoleChange("admin", TARGET_ID, "admin123"));

        assertTrue(challenges.findLatestUnusedByActorIdAndTargetId(ACTOR_ID, TARGET_ID).isEmpty());
    }

    private void seedChallenge(String code, Instant expiresAt, int attempts) {
        Instant createdAt = Instant.now().minus(1, ChronoUnit.MINUTES);
        RoleChangeChallenge challenge = new RoleChangeChallenge(null, ACTOR_ID, TARGET_ID, sha256(code),
                expiresAt, attempts, null, createdAt);
        challenges.save(challenge);
    }

    private static String sha256(String value) {
        try {
            MessageDigest digest = MessageDigest.getInstance("SHA-256");
            return HexFormat.of().formatHex(digest.digest(value.getBytes(StandardCharsets.UTF_8)));
        } catch (NoSuchAlgorithmException ex) {
            throw new IllegalStateException(ex);
        }
    }

    /** Repositorio en memoria para probar de verdad la logica del servicio. */
    private static final class InMemoryChallengeRepository implements RoleChangeChallengeRepositoryPort {

        private final List<RoleChangeChallenge> store = new ArrayList<>();
        private long sequence = 0;

        @Override
        public RoleChangeChallenge save(RoleChangeChallenge challenge) {
            if (challenge.getId() == null) {
                challenge.setId(++sequence);
            }
            int index = indexOf(challenge.getId());
            if (index >= 0) {
                store.set(index, challenge);
            } else {
                store.add(challenge);
            }
            return challenge;
        }

        @Override
        public Optional<RoleChangeChallenge> findLatestByActorIdAndTargetId(Long actorId, Long targetId) {
            return store.stream()
                    .filter(c -> c.getActorId().equals(actorId) && c.getTargetId().equals(targetId))
                    .max(Comparator.comparing(RoleChangeChallenge::getCreatedAt)
                            .thenComparing(RoleChangeChallenge::getId));
        }

        @Override
        public Optional<RoleChangeChallenge> findLatestUnusedByActorIdAndTargetId(Long actorId, Long targetId) {
            return store.stream()
                    .filter(c -> c.getActorId().equals(actorId) && c.getTargetId().equals(targetId) && !c.isUsed())
                    .max(Comparator.comparing(RoleChangeChallenge::getCreatedAt)
                            .thenComparing(RoleChangeChallenge::getId));
        }

        @Override
        public void invalidateActiveByActorIdAndTargetId(Long actorId, Long targetId, Instant usedAt) {
            store.stream()
                    .filter(c -> c.getActorId().equals(actorId) && c.getTargetId().equals(targetId) && !c.isUsed())
                    .forEach(c -> c.invalidate(usedAt));
        }

        int size() {
            return store.size();
        }

        private int indexOf(Long id) {
            for (int i = 0; i < store.size(); i++) {
                if (store.get(i).getId().equals(id)) {
                    return i;
                }
            }
            return -1;
        }
    }
}
