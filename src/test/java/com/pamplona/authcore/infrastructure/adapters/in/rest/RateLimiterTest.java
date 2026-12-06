package com.pamplona.authcore.infrastructure.adapters.in.rest;

import org.junit.jupiter.api.Test;

import java.util.concurrent.atomic.AtomicLong;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class RateLimiterTest {

    private final AtomicLong now = new AtomicLong(0);

    @Test
    void permiteHastaElMaximoDentroDeLaVentana() {
        RateLimiter limiter = new RateLimiter(2, 1000, now::get);

        assertTrue(limiter.allow("10.0.0.1"));
        assertTrue(limiter.allow("10.0.0.1"));
        assertFalse(limiter.allow("10.0.0.1"));
        assertEquals(1, limiter.secondsToRetry("10.0.0.1"));
    }

    @Test
    void vuelveAPermitirAlPasarLaVentana() {
        RateLimiter limiter = new RateLimiter(1, 1000, now::get);

        assertTrue(limiter.allow("10.0.0.1"));
        assertFalse(limiter.allow("10.0.0.1"));

        now.addAndGet(1001);

        assertTrue(limiter.allow("10.0.0.1"));
    }

    @Test
    void lasClavesDistintasNoSeAfectan() {
        RateLimiter limiter = new RateLimiter(1, 1000, now::get);

        assertTrue(limiter.allow("10.0.0.1"));
        assertFalse(limiter.allow("10.0.0.1"));
        assertTrue(limiter.allow("10.0.0.2"));
    }
}
