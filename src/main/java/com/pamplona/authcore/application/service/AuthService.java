package com.pamplona.authcore.application.service;

import com.pamplona.authcore.application.exception.AdminEmailNotConfiguredException;
import com.pamplona.authcore.application.exception.EmailAlreadyExistsException;
import com.pamplona.authcore.application.exception.EmailDeliveryException;
import com.pamplona.authcore.application.exception.EmailNotVerifiedException;
import com.pamplona.authcore.application.exception.InvalidCredentialsException;
import com.pamplona.authcore.application.exception.InvalidImageException;
import com.pamplona.authcore.application.exception.InvalidVerificationTokenException;
import com.pamplona.authcore.application.exception.RoleChangeCodeInvalidException;
import com.pamplona.authcore.application.exception.RoleChangeCooldownException;
import com.pamplona.authcore.application.exception.RoleChangeTooManyAttemptsException;
import com.pamplona.authcore.application.exception.UserAlreadyExistsException;
import com.pamplona.authcore.application.exception.UserNotFoundException;
import com.pamplona.authcore.application.ports.in.AssignRoleUseCase;
import com.pamplona.authcore.application.ports.in.CurrentUserUseCase;
import com.pamplona.authcore.application.ports.in.ListUsersUseCase;
import com.pamplona.authcore.application.ports.in.LoginUseCase;
import com.pamplona.authcore.application.ports.in.RegisterUserUseCase;
import com.pamplona.authcore.application.ports.in.RequestRoleChangeUseCase;
import com.pamplona.authcore.application.ports.in.ResendVerificationUseCase;
import com.pamplona.authcore.application.ports.in.RoleChangeChallengeResult;
import com.pamplona.authcore.application.ports.in.UpdateUserImageUseCase;
import com.pamplona.authcore.application.ports.in.VerifyEmailUseCase;
import com.pamplona.authcore.application.ports.out.EmailSenderPort;
import com.pamplona.authcore.application.ports.out.ImageStoragePort;
import com.pamplona.authcore.application.ports.out.Pagina;
import com.pamplona.authcore.application.ports.out.Paginacion;
import com.pamplona.authcore.application.ports.out.PasswordHasherPort;
import com.pamplona.authcore.application.ports.out.RoleChangeChallengeRepositoryPort;
import com.pamplona.authcore.application.ports.out.TokenProviderPort;
import com.pamplona.authcore.application.ports.out.UserRepositoryPort;
import com.pamplona.authcore.domain.Role;
import com.pamplona.authcore.domain.RoleChangeChallenge;
import com.pamplona.authcore.domain.User;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.security.SecureRandom;
import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.Base64;
import java.util.HashSet;
import java.util.HexFormat;
import java.util.List;
import java.util.Locale;
import java.util.Set;

/**
 * Servicio de aplicacion: implementa los casos de uso (puertos de entrada)
 * usando SOLO los puertos de salida. No importa nada de "infrastructure".
 */
@Service
public class AuthService implements RegisterUserUseCase, LoginUseCase, AssignRoleUseCase, RequestRoleChangeUseCase,
        ListUsersUseCase, UpdateUserImageUseCase, CurrentUserUseCase, VerifyEmailUseCase, ResendVerificationUseCase {

    private static final Logger log = LoggerFactory.getLogger(AuthService.class);
    private static final long MAX_IMAGE_BYTES = 2L * 1024 * 1024;
    private static final Set<String> ALLOWED_IMAGE_TYPES = Set.of("image/png", "image/jpeg", "image/webp");
    private static final long VERIFICATION_TOKEN_TTL_HOURS = 24;
    private static final int ROLE_CHALLENGE_TTL_MINUTES = 10;
    private static final long ROLE_CHALLENGE_COOLDOWN_SECONDS = 30;
    private static final SecureRandom RANDOM = new SecureRandom();

    private final UserRepositoryPort userRepository;
    private final PasswordHasherPort passwordHasher;
    private final TokenProviderPort tokenProvider;
    private final ImageStoragePort imageStorage;
    private final EmailSenderPort emailSender;
    private final RoleChangeChallengeRepositoryPort challengeRepository;

    public AuthService(UserRepositoryPort userRepository,
                        PasswordHasherPort passwordHasher,
                        TokenProviderPort tokenProvider,
                        ImageStoragePort imageStorage,
                        EmailSenderPort emailSender,
                        RoleChangeChallengeRepositoryPort challengeRepository) {
        this.userRepository = userRepository;
        this.passwordHasher = passwordHasher;
        this.tokenProvider = tokenProvider;
        this.imageStorage = imageStorage;
        this.emailSender = emailSender;
        this.challengeRepository = challengeRepository;
    }

    @Override
    public User register(String username, String rawPassword, String email, String imageUrl) {
        String normalizedUsername = normalizeUsername(username);
        validatePassword(rawPassword);
        String normalizedEmail = normalizeEmail(email);
        userRepository.findByUsername(normalizedUsername).ifPresent(u -> {
            throw new UserAlreadyExistsException(normalizedUsername);
        });
        if (normalizedEmail != null) {
            userRepository.findByEmail(normalizedEmail).ifPresent(u -> {
                throw new EmailAlreadyExistsException(normalizedEmail);
            });
        }
        Set<Role> defaultRoles = new HashSet<>(Set.of(Role.USER));
        User user = new User(null, normalizedUsername, passwordHasher.hash(rawPassword), defaultRoles,
                normalizeImageUrl(imageUrl), normalizedEmail, normalizedEmail == null, null, null);
        if (normalizedEmail != null) {
            String token = newVerificationToken();
            user.startEmailVerification(hashToken(token), Instant.now().plus(VERIFICATION_TOKEN_TTL_HOURS, ChronoUnit.HOURS));
            User saved = userRepository.save(user);
            sendVerificationQuietly(saved, token);
            return saved;
        }
        return userRepository.save(user);
    }

    private String normalizeUsername(String username) {
        String normalized = username == null ? "" : username.trim();
        if (normalized.length() < 3 || normalized.length() > 50) {
            throw new IllegalArgumentException("El usuario debe tener entre 3 y 50 caracteres");
        }
        if (normalized.chars().anyMatch(Character::isWhitespace)) {
            throw new IllegalArgumentException("El usuario no debe contener espacios");
        }
        return normalized;
    }

    private void validatePassword(String rawPassword) {
        boolean lengthOk = rawPassword != null && rawPassword.length() >= 8;
        boolean hasLetter = rawPassword != null && rawPassword.chars().anyMatch(Character::isLetter);
        boolean hasDigit = rawPassword != null && rawPassword.chars().anyMatch(Character::isDigit);
        if (!lengthOk || !hasLetter || !hasDigit) {
            throw new IllegalArgumentException("La contraseña debe tener al menos 8 caracteres, con letras y números");
        }
    }

    private String normalizeEmail(String email) {
        if (email == null || email.isBlank()) {
            return null;
        }
        return email.trim().toLowerCase(Locale.ROOT);
    }

    private String normalizeImageUrl(String imageUrl) {
        if (imageUrl == null || imageUrl.isBlank()) {
            return null;
        }
        return imageUrl.trim();
    }

    private String newVerificationToken() {
        byte[] bytes = new byte[32];
        RANDOM.nextBytes(bytes);
        return Base64.getUrlEncoder().withoutPadding().encodeToString(bytes);
    }

    private String hashToken(String token) {
        try {
            MessageDigest digest = MessageDigest.getInstance("SHA-256");
            return HexFormat.of().formatHex(digest.digest(token.getBytes(StandardCharsets.UTF_8)));
        } catch (NoSuchAlgorithmException ex) {
            throw new IllegalStateException("No se pudo generar el token de verificación", ex);
        }
    }

    private void sendVerificationQuietly(User user, String token) {
        try {
            emailSender.sendVerificationEmail(user.getEmail(), user.getUsername(), token);
        } catch (RuntimeException ex) {
            log.warn("No se pudo enviar el correo de verificación al usuario {}", user.getUsername());
        }
    }

    @Override
    public String login(String username, String rawPassword) {
        User user = userRepository.findByUsername(username)
                .orElseThrow(InvalidCredentialsException::new);

        if (!passwordHasher.matches(rawPassword, user.getPasswordHash())) {
            throw new InvalidCredentialsException();
        }
        if (user.needsEmailVerification()) {
            throw new EmailNotVerifiedException();
        }
        return tokenProvider.generateToken(user);
    }

    @Override
    public void verifyEmail(String token) {
        if (token == null || token.isBlank()) {
            throw new InvalidVerificationTokenException();
        }
        User user = userRepository.findByVerificationTokenHash(hashToken(token.trim()))
                .orElseThrow(InvalidVerificationTokenException::new);
        Instant expiresAt = user.getVerificationTokenExpiresAt();
        if (expiresAt == null || expiresAt.isBefore(Instant.now())) {
            throw new InvalidVerificationTokenException();
        }
        user.markEmailVerified();
        userRepository.save(user);
    }

    @Override
    public void resendVerification(String username) {
        String normalizedUsername = username == null ? "" : username.trim();
        userRepository.findByUsername(normalizedUsername)
                .filter(User::needsEmailVerification)
                .ifPresent(user -> {
                    String token = newVerificationToken();
                    user.startEmailVerification(hashToken(token),
                            Instant.now().plus(VERIFICATION_TOKEN_TTL_HOURS, ChronoUnit.HOURS));
                    User saved = userRepository.save(user);
                    sendVerificationQuietly(saved, token);
                });
    }

    @Override
    public RoleChangeChallengeResult requestRoleChange(String actorUsername, Long targetId, String rawPassword) {
        User actor = userRepository.findByUsername(actorUsername)
                .orElseThrow(() -> new UserNotFoundException(actorUsername));
        if (!passwordHasher.matches(rawPassword, actor.getPasswordHash())) {
            throw new InvalidCredentialsException();
        }
        if (actor.getEmail() == null || actor.getEmail().isBlank() || !actor.isEmailVerified()) {
            throw new AdminEmailNotConfiguredException();
        }
        User target = userRepository.findById(targetId)
                .orElseThrow(() -> new UserNotFoundException(targetId));

        Instant now = Instant.now();
        challengeRepository.findLatestByActorIdAndTargetId(actor.getId(), targetId)
                .ifPresent(last -> rejectCooldown(last, now));

        challengeRepository.invalidateActiveByActorIdAndTargetId(actor.getId(), targetId, now);

        String code = generateNumericCode();
        RoleChangeChallenge challenge = RoleChangeChallenge.issue(actor.getId(), targetId, hashToken(code),
                now, now.plus(ROLE_CHALLENGE_TTL_MINUTES, ChronoUnit.MINUTES));
        RoleChangeChallenge saved = challengeRepository.save(challenge);
        try {
            emailSender.sendRoleChangeCode(actor.getEmail(), actor.getUsername(), target.getUsername(),
                    code, ROLE_CHALLENGE_TTL_MINUTES);
        } catch (RuntimeException ex) {
            saved.invalidate(Instant.now());
            challengeRepository.save(saved);
            throw new EmailDeliveryException(
                    "No se pudo enviar el código de verificación por correo. Inténtalo de nuevo más tarde.", ex);
        }
        return new RoleChangeChallengeResult(maskEmail(actor.getEmail()), ROLE_CHALLENGE_TTL_MINUTES);
    }

    @Override
    public void assignRole(String actorUsername, Long targetId, Role role, String code) {
        User actor = userRepository.findByUsername(actorUsername)
                .orElseThrow(() -> new UserNotFoundException(actorUsername));
        User target = userRepository.findById(targetId)
                .orElseThrow(() -> new UserNotFoundException(targetId));

        RoleChangeChallenge challenge = challengeRepository
                .findLatestUnusedByActorIdAndTargetId(actor.getId(), targetId)
                .orElseThrow(RoleChangeCodeInvalidException::new);

        Instant now = Instant.now();
        if (challenge.isUsed() || challenge.isExpired(now)) {
            throw new RoleChangeCodeInvalidException();
        }
        if (challenge.hasAttemptsExhausted()) {
            throw new RoleChangeTooManyAttemptsException();
        }
        if (code == null || code.isBlank() || !challenge.matches(hashToken(code))) {
            challenge.registerFailedAttempt();
            challengeRepository.save(challenge);
            throw new RoleChangeCodeInvalidException();
        }

        challenge.consume(now);
        challengeRepository.save(challenge);
        target.addRole(role);
        userRepository.save(target);
    }

    private void rejectCooldown(RoleChangeChallenge last, Instant now) {
        Instant availableAt = last.getCreatedAt().plusSeconds(ROLE_CHALLENGE_COOLDOWN_SECONDS);
        if (now.isBefore(availableAt)) {
            long secondsRemaining = Math.max(1, availableAt.getEpochSecond() - now.getEpochSecond());
            throw new RoleChangeCooldownException(secondsRemaining);
        }
    }

    private String generateNumericCode() {
        return String.format("%06d", RANDOM.nextInt(1_000_000));
    }

    /** Enmascara local y dominio: alguien@ejemplo.com -> a***@e***.com */
    private String maskEmail(String email) {
        int at = email.indexOf('@');
        if (at <= 0) {
            return "***";
        }
        String local = email.substring(0, at);
        String domain = email.substring(at + 1);
        String maskedLocal = local.charAt(0) + "***";
        int dot = domain.lastIndexOf('.');
        String maskedDomain = dot > 0
                ? domain.charAt(0) + "***" + domain.substring(dot)
                : domain.charAt(0) + "***";
        return maskedLocal + "@" + maskedDomain;
    }

    @Override
    public List<User> listUsers() {
        return userRepository.findAll();
    }

    @Override
    public Pagina<User> listUsers(Paginacion paginacion) {
        return listUsers(null, null, paginacion);
    }

    @Override
    public Pagina<User> listUsers(String q, String rol, Paginacion paginacion) {
        String texto = q == null || q.isBlank() ? null : q.trim();
        Role rolFiltro = null;
        if (rol != null && !rol.isBlank()) {
            try {
                rolFiltro = Role.valueOf(rol.trim().toUpperCase(java.util.Locale.ROOT));
            } catch (IllegalArgumentException ignored) {
                rolFiltro = null;
            }
        }
        return userRepository.findAll(texto, rolFiltro, paginacion);
    }

    @Override
    public User currentUser(String username) {
        return userRepository.findByUsername(username)
                .orElseThrow(() -> new UserNotFoundException(username));
    }

    @Override
    public User updateImage(String username, byte[] content, String contentType) {
        User user = currentUser(username);
        validateImage(content, contentType);
        String imageUrl = imageStorage.uploadAvatar(content, user.getUsername());
        user.setImageUrl(imageUrl);
        return userRepository.save(user);
    }

    private void validateImage(byte[] content, String contentType) {
        if (content == null || content.length == 0) {
            throw new InvalidImageException("El archivo de imagen esta vacio");
        }
        if (content.length > MAX_IMAGE_BYTES) {
            throw new InvalidImageException("La imagen no puede superar los 2 MB");
        }
        if (contentType == null || !ALLOWED_IMAGE_TYPES.contains(contentType.toLowerCase(Locale.ROOT))) {
            throw new InvalidImageException("Formato de imagen no permitido; use PNG, JPG o WebP");
        }
    }
}
