package com.finsync.bankingsystem.gateway.domain.entity;

import org.springframework.data.annotation.Id;
import org.springframework.data.redis.core.RedisHash;
import org.springframework.data.redis.core.index.Indexed;

import java.time.Instant;

/**
 * Refresh token entity stored in Redis.
 * Refresh tokens have longer expiration than access tokens and can be used
 * to obtain new access tokens without re-authentication.
 */
@RedisHash(value = "refresh_tokens", timeToLive = 604800) // 7 days
public class RefreshToken {

    @Id
    private String id;
    
    @Indexed
    private String token;
    
    @Indexed
    private String username;
    
    private String role;
    
    private Instant expiryDate;
    
    private boolean revoked;

    public RefreshToken() {
    }

    public RefreshToken(String token, String username, String role, Instant expiryDate) {
        this.token = token;
        this.username = username;
        this.role = role;
        this.expiryDate = expiryDate;
        this.revoked = false;
    }

    // Getters and Setters
    public String getId() {
        return id;
    }

    public void setId(String id) {
        this.id = id;
    }

    public String getToken() {
        return token;
    }

    public void setToken(String token) {
        this.token = token;
    }

    public String getUsername() {
        return username;
    }

    public void setUsername(String username) {
        this.username = username;
    }

    public String getRole() {
        return role;
    }

    public void setRole(String role) {
        this.role = role;
    }

    public Instant getExpiryDate() {
        return expiryDate;
    }

    public void setExpiryDate(Instant expiryDate) {
        this.expiryDate = expiryDate;
    }

    public boolean isRevoked() {
        return revoked;
    }

    public void setRevoked(boolean revoked) {
        this.revoked = revoked;
    }

    public boolean isExpired() {
        return Instant.now().isAfter(this.expiryDate);
    }
}
