package com.pamplona.authcore.domain;

import java.time.Instant;
import java.util.HashSet;
import java.util.Set;

/**
 * Entidad de dominio pura: no tiene NINGUNA anotacion de Spring, JPA ni de
 * ningun framework. Esto es intencional - es el nucleo hexagonal y debe
 * poder compilarse y probarse sin depender de infraestructura.
 */
public class User {

    private Long id;
    private String username;
    private String passwordHash;
    private Set<Role> roles;
    private String imageUrl;
    private String email;
    private boolean emailVerified;
    private String verificationTokenHash;
    private Instant verificationTokenExpiresAt;

    public User(Long id, String username, String passwordHash, Set<Role> roles, String imageUrl) {
        this(id, username, passwordHash, roles, imageUrl, null, true, null, null);
    }

    public User(Long id, String username, String passwordHash, Set<Role> roles, String imageUrl,
                String email, boolean emailVerified, String verificationTokenHash,
                Instant verificationTokenExpiresAt) {
        this.id = id;
        this.username = username;
        this.passwordHash = passwordHash;
        this.roles = roles != null ? new HashSet<>(roles) : new HashSet<>();
        this.imageUrl = imageUrl;
        this.email = email;
        this.emailVerified = emailVerified;
        this.verificationTokenHash = verificationTokenHash;
        this.verificationTokenExpiresAt = verificationTokenExpiresAt;
    }

    public void addRole(Role role) {
        this.roles.add(role);
    }

    public boolean hasRole(Role role) {
        return this.roles.contains(role);
    }

    public boolean needsEmailVerification() {
        return email != null && !emailVerified;
    }

    public void startEmailVerification(String tokenHash, Instant expiresAt) {
        this.emailVerified = false;
        this.verificationTokenHash = tokenHash;
        this.verificationTokenExpiresAt = expiresAt;
    }

    public void markEmailVerified() {
        this.emailVerified = true;
        this.verificationTokenHash = null;
        this.verificationTokenExpiresAt = null;
    }

    public Long getId() {
        return id;
    }

    public void setId(Long id) {
        this.id = id;
    }

    public String getUsername() {
        return username;
    }

    public String getPasswordHash() {
        return passwordHash;
    }

    public Set<Role> getRoles() {
        return new HashSet<>(roles);
    }

    public String getImageUrl() {
        return imageUrl;
    }

    public void setImageUrl(String imageUrl) {
        this.imageUrl = imageUrl;
    }

    public String getEmail() {
        return email;
    }

    public void setEmail(String email) {
        this.email = email;
    }

    public boolean isEmailVerified() {
        return emailVerified;
    }

    public void setEmailVerified(boolean emailVerified) {
        this.emailVerified = emailVerified;
    }

    public String getVerificationTokenHash() {
        return verificationTokenHash;
    }

    public void setVerificationTokenHash(String verificationTokenHash) {
        this.verificationTokenHash = verificationTokenHash;
    }

    public Instant getVerificationTokenExpiresAt() {
        return verificationTokenExpiresAt;
    }

    public void setVerificationTokenExpiresAt(Instant verificationTokenExpiresAt) {
        this.verificationTokenExpiresAt = verificationTokenExpiresAt;
    }
}
