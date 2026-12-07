package com.pamplona.authcore.infrastructure.adapters.in.rest.dto;

import jakarta.validation.Validation;
import jakarta.validation.Validator;
import jakarta.validation.ValidatorFactory;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class AdminCreateUserRequestValidationTest {

    private static ValidatorFactory factory;
    private static Validator validator;

    @BeforeAll
    static void setUp() {
        factory = Validation.buildDefaultValidatorFactory();
        validator = factory.getValidator();
    }

    @AfterAll
    static void tearDown() {
        factory.close();
    }

    @Test
    void aceptaUnUsuarioSinCorreo() {
        AdminCreateUserRequest request = new AdminCreateUserRequest("vendedor1", "Clave2026x", null, null);

        assertTrue(validator.validate(request).isEmpty());
    }

    @Test
    void aceptaUnCorreoValido() {
        AdminCreateUserRequest request =
                new AdminCreateUserRequest("vendedor1", "Clave2026x", "vendedor1@example.com", null);

        assertTrue(validator.validate(request).isEmpty());
    }

    @Test
    void rechazaUnCorreoInvalido() {
        AdminCreateUserRequest request =
                new AdminCreateUserRequest("vendedor1", "Clave2026x", "no-es-correo", null);

        assertTrue(violaciones(request).stream().anyMatch(v -> v.equals("email")));
    }

    @Test
    void rechazaUnUsuarioConEspacios() {
        AdminCreateUserRequest request = new AdminCreateUserRequest("josue rangel", "Clave2026x", null, null);

        assertTrue(violaciones(request).contains("username"));
    }

    @Test
    void rechazaUnaImagenQueNoEsUrl() {
        AdminCreateUserRequest request =
                new AdminCreateUserRequest("vendedor1", "Clave2026x", null, "foto.png");

        assertFalse(validator.validate(request).isEmpty());
    }

    private static java.util.List<String> violaciones(AdminCreateUserRequest request) {
        return validator.validate(request).stream()
                .map(v -> v.getPropertyPath().toString())
                .toList();
    }
}
