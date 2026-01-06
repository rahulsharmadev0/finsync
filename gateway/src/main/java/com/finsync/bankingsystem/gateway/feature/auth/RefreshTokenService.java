package com.finsync.bankingsystem.gateway.feature.auth;

import com.finsync.bankingsystem.gateway.domain.entity.RefreshToken;
import com.finsync.bankingsystem.gateway.domain.repository.RefreshTokenRepository;
import com.finsync.bankingsystem.gateway.core.exception.InvalidRefreshTokenException;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Instant;
import java.util.UUID;

/**
 * Service for managing refresh tokens.
 * Refresh tokens allow users to obtain new access tokens without re-authentication.
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class RefreshTokenService {

    private final RefreshTokenRepository refreshTokenRepository;

    @Value("${jwt.refresh-expiration:604800000}") // 7 days default
    private Long refreshTokenExpiration;

    /**
     * Create a new refresh token for a user.
     */
    @Transactional
    public RefreshToken createRefreshToken(String username, String role) {
        // Delete any existing refresh token for this user
        refreshTokenRepository.findByUsername(username)
                .ifPresent(refreshTokenRepository::delete);

        // Generate new refresh token
        String token = UUID.randomUUID().toString();
        Instant expiryDate = Instant.now().plusMillis(refreshTokenExpiration);

        RefreshToken refreshToken = new RefreshToken(token, username, role, expiryDate);
        refreshToken = refreshTokenRepository.save(refreshToken);

        log.info("Created refresh token for user: {}, expires: {}", username, expiryDate);
        return refreshToken;
    }

    /**
     * Verify and retrieve refresh token.
     */
    public RefreshToken verifyRefreshToken(String token) {
        RefreshToken refreshToken = refreshTokenRepository.findByToken(token)
                .orElseThrow(() -> new InvalidRefreshTokenException("Refresh token not found"));

        if (refreshToken.isRevoked()) {
            log.warn("Attempted to use revoked refresh token: {}", token);
            throw new InvalidRefreshTokenException("Refresh token has been revoked");
        }

        if (refreshToken.isExpired()) {
            log.warn("Attempted to use expired refresh token: {}", token);
            refreshTokenRepository.delete(refreshToken);
            throw new InvalidRefreshTokenException("Refresh token has expired");
        }

        return refreshToken;
    }

    /**
     * Revoke a refresh token (logout).
     */
    @Transactional
    public void revokeRefreshToken(String token) {
        refreshTokenRepository.findByToken(token).ifPresent(refreshToken -> {
            refreshToken.setRevoked(true);
            refreshTokenRepository.save(refreshToken);
            log.info("Revoked refresh token for user: {}", refreshToken.getUsername());
        });
    }

    /**
     * Revoke all refresh tokens for a user.
     */
    @Transactional
    public void revokeAllUserTokens(String username) {
        refreshTokenRepository.deleteByUsername(username);
        log.info("Revoked all refresh tokens for user: {}", username);
    }
}
