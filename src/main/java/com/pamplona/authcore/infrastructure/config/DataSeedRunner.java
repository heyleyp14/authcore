package com.pamplona.authcore.infrastructure.config;

import com.pamplona.authcore.application.ports.out.PasswordHasherPort;
import com.pamplona.authcore.application.ports.out.UserRepositoryPort;
import com.pamplona.authcore.domain.Role;
import com.pamplona.authcore.domain.User;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.CommandLineRunner;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.core.Ordered;
import org.springframework.core.annotation.Order;
import org.springframework.stereotype.Component;

import java.util.HashSet;
import java.util.List;
import java.util.Set;

/**
 * Seed de desarrollo: crea 10 usuarios de ejemplo SOLO si la tabla de usuarios
 * esta vacia. Corre antes de AdminBootstrapRunner para que el admin del seed
 * sea el mismo que ese runner espera y no se duplique.
 *
 * <p>Las fotos son retratos reales ya subidos a Cloudinary; aqui solo se guarda
 * su URL. Si la base ya existe, se reparan las URLs de los usuarios demo que
 * apunten al cloud obsoleto o que se hayan quedado vacias, sin tocar fotos
 * validas que el usuario haya subido despues.</p>
 */
@Component
@Order(Ordered.HIGHEST_PRECEDENCE)
@ConditionalOnProperty(name = "authcore.seed.enabled", havingValue = "true", matchIfMissing = true)
public class DataSeedRunner implements CommandLineRunner {

    private static final Logger log = LoggerFactory.getLogger(DataSeedRunner.class);

    /** Cloud que se uso en una version anterior y ya no existe. */
    private static final String CLOUD_OBSOLETO = "ferreteria-murano3d";
    private static final String FOTO_HEYLEY =
            "https://res.cloudinary.com/rln6jzqz/image/upload/v1796602014/ferreteria/usuarios/ce96nnlfndresafnmupy.jpg";

    private static final List<SeedUser> DEMO_USERS = List.of(
            new SeedUser("admin", "admin123", Set.of(Role.ADMIN, Role.USER),
                    "https://res.cloudinary.com/rln6jzqz/image/upload/v1793580170/kg7bkkni46siyo835blb.jpg", null),
            new SeedUser("heyley", "Demo1234", Set.of(Role.ADMIN, Role.USER),
                    FOTO_HEYLEY, "heyleyparada14@gmail.com"),
            new SeedUser("juandavid", "Demo1234", Set.of(Role.ADMIN, Role.USER),
                    null, "juandavidbp2006@gmail.com"),
            new SeedUser("maria.gomez", "Demo1234", Set.of(Role.USER),
                    "https://res.cloudinary.com/rln6jzqz/image/upload/v1796587818/ferreteria/usuarios/maria-gomez.jpg", null),
            new SeedUser("juan.perez", "Demo1234", Set.of(Role.USER),
                    "https://res.cloudinary.com/rln6jzqz/image/upload/v1796587801/ferreteria/usuarios/juan-perez.jpg", null),
            new SeedUser("ana.rodriguez", "Demo1234", Set.of(Role.USER),
                    "https://res.cloudinary.com/rln6jzqz/image/upload/v1796587802/ferreteria/usuarios/ana-rodriguez.jpg", null),
            new SeedUser("carlos.mendoza", "Demo1234", Set.of(Role.USER),
                    "https://res.cloudinary.com/rln6jzqz/image/upload/v1796587819/ferreteria/usuarios/carlos-mendoza.jpg", null),
            new SeedUser("lucia.fernandez", "Demo1234", Set.of(Role.USER),
                    "https://res.cloudinary.com/rln6jzqz/image/upload/v1796587803/ferreteria/usuarios/lucia-fernandez.jpg", null),
            new SeedUser("diego.ramirez", "Demo1234", Set.of(Role.USER),
                    "https://res.cloudinary.com/rln6jzqz/image/upload/v1796587804/ferreteria/usuarios/diego-ramirez.jpg", null),
            new SeedUser("sofia.torres", "Demo1234", Set.of(Role.USER),
                    "https://res.cloudinary.com/rln6jzqz/image/upload/v1796587805/ferreteria/usuarios/sofia-torres.jpg", null),
            new SeedUser("miguel.vargas", "Demo1234", Set.of(Role.USER),
                    "https://res.cloudinary.com/rln6jzqz/image/upload/v1796587806/ferreteria/usuarios/miguel-vargas.jpg", null),
            new SeedUser("valentina.rojas", "Demo1234", Set.of(Role.USER),
                    "https://res.cloudinary.com/rln6jzqz/image/upload/v1796587807/ferreteria/usuarios/valentina-rojas.jpg", null)
    );

    private final UserRepositoryPort userRepository;
    private final PasswordHasherPort passwordHasher;

    public DataSeedRunner(UserRepositoryPort userRepository, PasswordHasherPort passwordHasher) {
        this.userRepository = userRepository;
        this.passwordHasher = passwordHasher;
    }

    @Override
    public void run(String... args) {
        if (!userRepository.findAll().isEmpty()) {
            int reparados = repararFotosDemo();
            if (reparados == 0) {
                log.info("Seed omitido: ya existen usuarios en la base de datos.");
            } else {
                log.info("Seed omitido, pero se repararon las fotos de {} usuarios demo.", reparados);
            }
            return;
        }

        for (SeedUser seed : DEMO_USERS) {
            User user = new User(null, seed.username(), passwordHasher.hash(seed.password()),
                    new HashSet<>(seed.roles()), seed.imageUrl(), seed.email(), true, null, null);
            userRepository.save(user);
        }

        log.warn("=================================================================");
        log.warn(" Seed de desarrollo creado: {} usuarios de ejemplo.", DEMO_USERS.size());
        log.warn("   admin / admin123  (ADMIN y USER)");
        log.warn("   heyley, juandavid / Demo1234  (ADMIN y USER, correo verificado)");
        log.warn("   resto de usuarios / Demo1234  (USER)");
        log.warn(" Desactiva el seed con authcore.seed.enabled=false en produccion.");
        log.warn("=================================================================");
    }

    /** Rellena solo las fotos ausentes o que apuntan al cloud obsoleto. */
    private int repararFotosDemo() {
        int reparados = 0;
        for (SeedUser seed : DEMO_USERS) {
            if (seed.imageUrl() == null) {
                continue;
            }
            User user = userRepository.findByUsername(seed.username()).orElse(null);
            if (user == null) {
                continue;
            }
            String actual = user.getImageUrl();
            if (actual == null || actual.isBlank() || actual.contains(CLOUD_OBSOLETO)) {
                user.setImageUrl(seed.imageUrl());
                userRepository.save(user);
                reparados++;
            }
        }
        return reparados;
    }

    private record SeedUser(String username, String password, Set<Role> roles, String imageUrl, String email) {
    }
}
