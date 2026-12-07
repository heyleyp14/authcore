package com.pamplona.authcore.infrastructure.config;

import com.pamplona.authcore.application.ports.out.Pagina;
import com.pamplona.authcore.application.ports.out.Paginacion;
import com.pamplona.authcore.application.ports.out.PasswordHasherPort;
import com.pamplona.authcore.application.ports.out.UserRepositoryPort;
import com.pamplona.authcore.domain.Role;
import com.pamplona.authcore.domain.User;
import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Optional;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

class DataSeedRunnerTest {

    private final FakeUserRepository repository = new FakeUserRepository();
    private final DataSeedRunner runner = new DataSeedRunner(repository, new FakePasswordHasher());

    @Test
    void siembraDoceUsuariosConLosDosAdminsDeCorreo() {
        runner.run();

        assertEquals(12, repository.findAll().size());

        User heyley = repository.findByUsername("heyley").orElseThrow();
        assertEquals("heyleyparada14@gmail.com", heyley.getEmail());
        assertTrue(heyley.isEmailVerified());
        assertTrue(heyley.getRoles().containsAll(Set.of(Role.ADMIN, Role.USER)));
        assertNotNull(heyley.getImageUrl());

        User juandavid = repository.findByUsername("juandavid").orElseThrow();
        assertEquals("juandavidbp2006@gmail.com", juandavid.getEmail());
        assertTrue(juandavid.isEmailVerified());
        assertTrue(juandavid.getRoles().containsAll(Set.of(Role.ADMIN, Role.USER)));
        assertNull(juandavid.getImageUrl());
    }

    @Test
    void noCreaUsuariosSiLaTablaYaTieneDatos() {
        repository.save(new User(null, "existente", "hash", new HashSet<>(Set.of(Role.USER)), null));

        runner.run();

        assertEquals(1, repository.findAll().size());
        assertTrue(repository.findByUsername("heyley").isEmpty());
    }

    @Test
    void reparaLaFotoDeHeyleyCuandoFalta() {
        repository.save(new User(null, "heyley", "hash", new HashSet<>(Set.of(Role.ADMIN)),
                null, "heyleyparada14@gmail.com", true, null, null));

        runner.run();

        assertNotNull(repository.findByUsername("heyley").orElseThrow().getImageUrl());
    }

    @Test
    void noTocaUsuariosDelSeedSinFoto() {
        repository.save(new User(null, "juandavid", "hash", new HashSet<>(Set.of(Role.ADMIN)),
                null, "juandavidbp2006@gmail.com", true, null, null));

        runner.run();

        assertNull(repository.findByUsername("juandavid").orElseThrow().getImageUrl());
        assertEquals(1, repository.findAll().size());
    }

    private static final class FakePasswordHasher implements PasswordHasherPort {

        @Override
        public String hash(String rawPassword) {
            return "hash:" + rawPassword;
        }

        @Override
        public boolean matches(String rawPassword, String hashedPassword) {
            return hashedPassword.equals(hash(rawPassword));
        }
    }

    private static final class FakeUserRepository implements UserRepositoryPort {

        private final List<User> usuarios = new ArrayList<>();
        private long nextId = 1;

        @Override
        public User save(User user) {
            User guardado = new User(nextId++, user.getUsername(), user.getPasswordHash(),
                    new HashSet<>(user.getRoles()), user.getImageUrl(), user.getEmail(),
                    user.isEmailVerified(), null, null);
            usuarios.removeIf(u -> u.getUsername().equals(guardado.getUsername()));
            usuarios.add(guardado);
            return guardado;
        }

        @Override
        public Optional<User> findByUsername(String username) {
            return usuarios.stream().filter(u -> u.getUsername().equals(username)).findFirst();
        }

        @Override
        public Optional<User> findByEmail(String email) {
            return usuarios.stream().filter(u -> email.equals(u.getEmail())).findFirst();
        }

        @Override
        public Optional<User> findByVerificationTokenHash(String tokenHash) {
            return Optional.empty();
        }

        @Override
        public Optional<User> findById(Long id) {
            return usuarios.stream().filter(u -> u.getId().equals(id)).findFirst();
        }

        @Override
        public List<User> findAll() {
            return List.copyOf(usuarios);
        }

        @Override
        public Pagina<User> findAll(Paginacion paginacion) {
            return new Pagina<>(findAll(), usuarios.size(), paginacion.pagina(), paginacion.tamano());
        }
    }
}
