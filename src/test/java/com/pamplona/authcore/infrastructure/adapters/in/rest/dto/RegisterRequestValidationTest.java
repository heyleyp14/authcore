package com.pamplona.authcore.infrastructure.adapters.in.rest.dto;

import jakarta.validation.Validation;
import jakarta.validation.Validator;
import jakarta.validation.ValidatorFactory;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class RegisterRequestValidationTest {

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

    private boolean rechazaElCorreo(String email) {
        RegisterRequest request = new RegisterRequest("cajero2", "Clave2026x", email, null);
        return validator.validate(request).stream()
                .anyMatch(v -> v.getPropertyPath().toString().equals("email"));
    }

    @Test
    void exigeElCorreoEnElRegistroPublico() {
        assertTrue(rechazaElCorreo(null), "el correo nulo debe rechazarse");
        assertTrue(rechazaElCorreo("   "), "el correo en blanco debe rechazarse");
    }

    @Test
    void aceptaUnCorreoValido() {
        assertFalse(rechazaElCorreo("cajero2@example.com"));
    }
}
