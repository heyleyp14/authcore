package com.pamplona.authcore.infrastructure.adapters.in.rest;

import java.util.concurrent.ConcurrentHashMap;
import java.util.function.LongSupplier;

/**
 * Limitador de solicitudes por ventana fija en memoria.
 * No comparte estado entre instancias; es suficiente para el despliegue de una sola EC2.
 */
public class RateLimiter {

    private static final int MAX_TRACKED_KEYS = 10_000;

    private final int maxRequests;
    private final long windowMs;
    private final LongSupplier clock;
    private final ConcurrentHashMap<String, Window> windows = new ConcurrentHashMap<>();

    public RateLimiter(int maxRequests, long windowMs) {
        this(maxRequests, windowMs, System::currentTimeMillis);
    }

    RateLimiter(int maxRequests, long windowMs, LongSupplier clock) {
        if (maxRequests < 1 || windowMs < 1) {
            throw new IllegalArgumentException("Los limites del rate limiter deben ser positivos");
        }
        this.maxRequests = maxRequests;
        this.windowMs = windowMs;
        this.clock = clock;
    }

    public boolean allow(String key) {
        long now = clock.getAsLong();
        if (windows.size() > MAX_TRACKED_KEYS) {
            purgeExpired(now);
        }
        Window window = windows.compute(key, (k, current) -> {
            if (current == null || now - current.start >= windowMs) {
                return new Window(now, 1);
            }
            return new Window(current.start, current.count + 1);
        });
        return window.count <= maxRequests;
    }

    public long secondsToRetry(String key) {
        Window window = windows.get(key);
        if (window == null) {
            return 0;
        }
        long remaining = window.start + windowMs - clock.getAsLong();
        return Math.max(1, (remaining + 999) / 1000);
    }

    private void purgeExpired(long now) {
        windows.entrySet().removeIf(entry -> now - entry.getValue().start >= windowMs);
    }

    private record Window(long start, int count) {
    }
}
