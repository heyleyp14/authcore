package com.pamplona.authcore.infrastructure.adapters.in.rest;

import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;
import org.springframework.web.filter.OncePerRequestFilter;

import java.io.IOException;
import java.nio.charset.StandardCharsets;

/**
 * Limita los intentos sobre los endpoints publicos de autenticacion.
 * Sin este control, el registro y el login abiertos permiten crear cuentas
 * o probar contrasenas de forma masiva.
 */
@Component
public class PublicAuthRateLimitFilter extends OncePerRequestFilter {

    private static final String LOGIN_PATH = "/api/auth/login";
    private static final String REGISTER_PATH = "/api/auth/register";
    private static final String RESEND_PATH = "/api/auth/resend-verification";

    private final RateLimiter loginLimiter;
    private final RateLimiter registerLimiter;

    public PublicAuthRateLimitFilter(
            @Value("${authcore.rate-limit.login.max-requests:30}") int loginMaxRequests,
            @Value("${authcore.rate-limit.login.window-seconds:60}") long loginWindowSeconds,
            @Value("${authcore.rate-limit.register.max-requests:20}") int registerMaxRequests,
            @Value("${authcore.rate-limit.register.window-seconds:3600}") long registerWindowSeconds) {
        this.loginLimiter = new RateLimiter(loginMaxRequests, loginWindowSeconds * 1000);
        this.registerLimiter = new RateLimiter(registerMaxRequests, registerWindowSeconds * 1000);
    }

    @Override
    protected boolean shouldNotFilter(HttpServletRequest request) {
        if (!"POST".equalsIgnoreCase(request.getMethod())) {
            return true;
        }
        String path = request.getRequestURI();
        return !LOGIN_PATH.equals(path) && !REGISTER_PATH.equals(path) && !RESEND_PATH.equals(path);
    }

    @Override
    protected void doFilterInternal(HttpServletRequest request, HttpServletResponse response, FilterChain chain)
            throws ServletException, IOException {
        RateLimiter limiter = LOGIN_PATH.equals(request.getRequestURI()) ? loginLimiter : registerLimiter;
        String client = clientKey(request);
        if (!limiter.allow(client)) {
            response.setStatus(429);
            response.setHeader("Retry-After", Long.toString(limiter.secondsToRetry(client)));
            response.setContentType("application/json");
            response.setCharacterEncoding(StandardCharsets.UTF_8.name());
            response.getWriter().write("{\"error\":\"Demasiadas solicitudes. Espere un momento e intente de nuevo.\"}");
            return;
        }
        chain.doFilter(request, response);
    }

    static String clientKey(HttpServletRequest request) {
        String realIp = request.getHeader("X-Real-IP");
        if (realIp != null && !realIp.isBlank()) {
            return realIp.trim();
        }
        String forwarded = request.getHeader("X-Forwarded-For");
        if (forwarded != null && !forwarded.isBlank()) {
            String[] parts = forwarded.split(",");
            return parts[parts.length - 1].trim();
        }
        return request.getRemoteAddr();
    }
}
