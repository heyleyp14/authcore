package com.pamplona.authcore.domain;

import java.time.Instant;

/**
 * Reto de un solo uso para confirmar un cambio de rol sensible (por ejemplo,
 * promover a ADMIN). Es una entidad de dominio pura: no depende de Spring, JPA
 * ni HTTP. Guarda unicamente el hash del codigo; el codigo en claro solo viaja
 * en el correo.
 */
public class RoleChangeChallenge {

    /** Numero maximo de intentos fallidos antes de bloquear el reto. */
    public static final int MAX_ATTEMPTS = 5;

    private Long id;
    private final Long actorId;
    private final Long targetId;
    private final String codeHash;
    private final Instant expiresAt;
    private int attempts;
    private Instant usedAt;
    private final Instant createdAt;

    public RoleChangeChallenge(Long id, Long actorId, Long targetId, String codeHash,
                               Instant expiresAt, int attempts, Instant usedAt, Instant createdAt) {
        this.id = id;
        this.actorId = actorId;
        this.targetId = targetId;
        this.codeHash = codeHash;
        this.expiresAt = expiresAt;
        this.attempts = attempts;
        this.usedAt = usedAt;
        this.createdAt = createdAt;
    }

    /** Crea un reto nuevo, no usado y sin intentos. */
    public static RoleChangeChallenge issue(Long actorId, Long targetId, String codeHash,
                                            Instant createdAt, Instant expiresAt) {
        return new RoleChangeChallenge(null, actorId, targetId, codeHash, expiresAt, 0, null, createdAt);
    }

    public boolean isUsed() {
        return usedAt != null;
    }

    public boolean isExpired(Instant now) {
        return !now.isBefore(expiresAt);
    }

    public boolean hasAttemptsExhausted() {
        return attempts >= MAX_ATTEMPTS;
    }

    public boolean matches(String candidateHash) {
        return codeHash.equals(candidateHash);
    }

    /** Registra un intento fallido; el codigo sigue sin usarse. */
    public void registerFailedAttempt() {
        this.attempts++;
    }

    /** Consume el reto en un uso exitoso. */
    public void consume(Instant now) {
        this.usedAt = now;
    }

    /** Invalida el reto sin asignarlo (por ejemplo, si el correo no se pudo enviar). */
    public void invalidate(Instant now) {
        if (this.usedAt == null) {
            this.usedAt = now;
        }
    }

    public Long getId() {
        return id;
    }

    public void setId(Long id) {
        this.id = id;
    }

    public Long getActorId() {
        return actorId;
    }

    public Long getTargetId() {
        return targetId;
    }

    public String getCodeHash() {
        return codeHash;
    }

    public Instant getExpiresAt() {
        return expiresAt;
    }

    public int getAttempts() {
        return attempts;
    }

    public Instant getUsedAt() {
        return usedAt;
    }

    public Instant getCreatedAt() {
        return createdAt;
    }
}
