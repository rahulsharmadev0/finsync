package com.finsync.bankingsystem.gateway.domain.entity;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;
import org.springframework.data.annotation.CreatedDate;
import org.springframework.data.annotation.Id;
import org.springframework.data.annotation.LastModifiedDate;
import org.springframework.data.annotation.Transient;
import org.springframework.data.domain.Persistable;
import org.springframework.data.relational.core.mapping.Table;

import java.time.LocalDateTime;
import java.util.UUID;

/**
 * User entity for authentication and authorization.
 * Stores user credentials and profile information.
 */
@Data
@Builder
@AllArgsConstructor
@Table("users")
public class User implements Persistable<String> {

    @Id
    private String id;

    @Transient
    @Builder.Default
    private boolean isNew = true;

    private String username;
    private String email;
    private String passwordHash;
    private String role; // ADMIN, TELLER, CUSTOMER
    private String firstName;
    private String lastName;

    @Builder.Default
    private boolean enabled = true;

    @Builder.Default
    private boolean locked = false;

    @Builder.Default
    private int failedLoginAttempts = 0;

    private LocalDateTime lastLoginAt;
    private LocalDateTime passwordChangedAt;

    @CreatedDate
    private LocalDateTime createdAt;

    @LastModifiedDate
    private LocalDateTime updatedAt;

    private String resetToken;
    private LocalDateTime resetTokenExpiry;

    // No-arg constructor to initialize defaults (UUID id + timestamps)
    public User() {
        this.id = UUID.randomUUID().toString();
        this.enabled = true;
        this.locked = false;
        this.failedLoginAttempts = 0;
        this.createdAt = LocalDateTime.now();
        this.updatedAt = LocalDateTime.now();
    }

    // Persistable implementation
    @Override
    public String getId() {
        return id;
    }

    @Override
    public boolean isNew() {
        return isNew || createdAt == null;
    }

    public void markPersisted() {
        this.isNew = false;
    }

    // Helpers for authentication flows
    public void incrementFailedAttempts() {
        this.failedLoginAttempts = this.failedLoginAttempts + 1;
    }

    public void resetFailedAttempts() {
        this.failedLoginAttempts = 0;
    }

    public void updateLastLogin() {
        this.lastLoginAt = LocalDateTime.now();
    }
}
