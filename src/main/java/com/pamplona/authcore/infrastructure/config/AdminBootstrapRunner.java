package com.pamplona.authcore.infrastructure.config;

import com.pamplona.authcore.application.ports.out.PasswordHasherPort;
import com.pamplona.authcore.application.ports.out.UserRepositoryPort;
import com.pamplona.authcore.domain.Role;
import com.pamplona.authcore.domain.User;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.CommandLineRunner;
import org.springframework.stereotype.Component;

import java.util.HashSet;
import java.util.Locale;
import java.util.Optional;
import java.util.Set;

/**
 * Crea un usuario admin por defecto al arrancar, SOLO si no existe todavia.
 * Resuelve el problema de "quien asigna el primer rol ADMIN" sin necesitar
 * acceso directo a la base de datos.
 *
 * <p>Si se configura authcore.admin.email (o ADMIN_EMAIL), el admin queda con
 * ese correo marcado como verificado para poder recibir los codigos de
 * confirmacion de cambios de rol. Si el admin ya existe sin correo, se le
 * asigna el configurado.</p>
 */
@Component
public class AdminBootstrapRunner implements CommandLineRunner {

    private static final Logger log = LoggerFactory.getLogger(AdminBootstrapRunner.class);
    private static final String DEFAULT_ADMIN_USERNAME = "admin";
    private static final String DEFAULT_ADMIN_PASSWORD = "admin123";

    private final UserRepositoryPort userRepository;
    private final PasswordHasherPort passwordHasher;
    private final String adminEmail;

    public AdminBootstrapRunner(UserRepositoryPort userRepository, PasswordHasherPort passwordHasher,
                                @Value("${authcore.admin.email:}") String adminEmail) {
        this.userRepository = userRepository;
        this.passwordHasher = passwordHasher;
        this.adminEmail = adminEmail;
    }

    @Override
    public void run(String... args) {
        String email = normalizeEmail(adminEmail);
        Optional<User> existing = userRepository.findByUsername(DEFAULT_ADMIN_USERNAME);
        if (existing.isEmpty()) {
            Set<Role> roles = new HashSet<>(Set.of(Role.ADMIN, Role.USER));
            User admin = new User(null, DEFAULT_ADMIN_USERNAME,
                    passwordHasher.hash(DEFAULT_ADMIN_PASSWORD), roles, null, email, true, null, null);
            userRepository.save(admin);
            log.warn("=================================================================");
            log.warn(" Usuario admin creado automaticamente:");
            log.warn("   username: {}", DEFAULT_ADMIN_USERNAME);
            log.warn("   password: {}", DEFAULT_ADMIN_PASSWORD);
            log.warn("   email: {}", email == null ? "(sin correo; ADMIN_EMAIL no configurado)" : email);
            log.warn(" CAMBIA esta contrasena si el servicio queda expuesto o compartido.");
            log.warn("=================================================================");
            return;
        }

        User admin = existing.get();
        boolean missingEmail = admin.getEmail() == null || admin.getEmail().isBlank();
        if (missingEmail && email != null) {
            admin.setEmail(email);
            admin.setEmailVerified(true);
            userRepository.save(admin);
            log.info("Correo del admin configurado desde ADMIN_EMAIL: {}", email);
        }
    }

    private String normalizeEmail(String email) {
        if (email == null || email.isBlank()) {
            return null;
        }
        return email.trim().toLowerCase(Locale.ROOT);
    }
}
