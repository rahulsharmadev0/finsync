package com.finsync.bankingsystem.gateway.feature.auth;

import com.finsync.bankingsystem.gateway.domain.entity.User;
import com.finsync.bankingsystem.gateway.domain.repository.UserRepository;
import com.finsync.bankingsystem.gateway.core.validation.Valids;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.validation.annotation.Validated;

import java.time.LocalDateTime;
import java.util.Optional;
import java.util.UUID;

/**
 * Service for user management operations.
 * Handles user registration, password reset, and account management.
 */
@Slf4j
@Service
@Validated
@RequiredArgsConstructor
public class UserService {

    private final UserRepository userRepository;
    private final PasswordEncoder passwordEncoder;

    private static final int MAX_FAILED_ATTEMPTS = 5;
    private static final int RESET_TOKEN_VALIDITY_HOURS = 1;

    /**
     * Register a new user.
     */
    @Transactional
    public User registerUser(String username, String email, @Valids.StrongPassword String password, 
                            String firstName, String lastName, String role) {
        
        // Validate username
        if (userRepository.existsByUsername(username)) {
            throw new IllegalArgumentException("Username already exists");
        }
        
        // Validate email
        if (userRepository.existsByEmail(email)) {
            throw new IllegalArgumentException("Email already registered");
        }
        
        // Create user
        User user = new User();
        user.setUsername(username);
        user.setEmail(email);
        user.setPasswordHash(passwordEncoder.encode(password));
        user.setFirstName(firstName);
        user.setLastName(lastName);
        user.setRole(role != null ? role : "CUSTOMER"); // Default role
        user.setPasswordChangedAt(LocalDateTime.now());
        
        user = userRepository.save(user);
        log.info("User registered successfully: {}", username);
        
        return user;
    }

    /**
     * Authenticate user and return user object if valid.
     */
    @Transactional
    public Optional<User> authenticateUser(String username, String password) {
        Optional<User> userOpt = userRepository.findByUsername(username);
        
        if (userOpt.isEmpty()) {
            log.warn("Authentication failed - user not found: {}", username);
            return Optional.empty();
        }
        
        User user = userOpt.get();
        
        // Check if account is locked
        if (user.isLocked()) {
            log.warn("Authentication failed - account locked: {}", username);
            return Optional.empty();
        }
        
        // Check if account is enabled
        if (!user.isEnabled()) {
            log.warn("Authentication failed - account disabled: {}", username);
            return Optional.empty();
        }
        
        // Verify password
        if (!passwordEncoder.matches(password, user.getPasswordHash())) {
            // Increment failed attempts
            user.incrementFailedAttempts();
            
            // Lock account if max attempts reached
            if (user.getFailedLoginAttempts() >= MAX_FAILED_ATTEMPTS) {
                user.setLocked(true);
                log.warn("Account locked due to too many failed attempts: {}", username);
            }
            
            userRepository.save(user);
            return Optional.empty();
        }
        
        // Successful authentication - reset failed attempts
        user.resetFailedAttempts();
        user.updateLastLogin();
        userRepository.save(user);
        
        log.info("User authenticated successfully: {}", username);
        return Optional.of(user);
    }

    /**
     * Initiate password reset - generate reset token.
     */
    @Transactional
    public String initiatePasswordReset(String email) {
        Optional<User> userOpt = userRepository.findByEmail(email);
        
        if (userOpt.isEmpty()) {
            // Don't reveal if email exists or not (security best practice)
            log.warn("Password reset requested for non-existent email: {}", email);
            return null;
        }
        
        User user = userOpt.get();
        
        // Generate reset token
        String resetToken = UUID.randomUUID().toString();
        user.setResetToken(resetToken);
        user.setResetTokenExpiry(LocalDateTime.now().plusHours(RESET_TOKEN_VALIDITY_HOURS));
        
        userRepository.save(user);
        log.info("Password reset token generated for user: {}", user.getUsername());
        
        // TODO: Send email with reset link
        // emailService.sendPasswordResetEmail(user.getEmail(), resetToken);
        
        return resetToken;
    }

    /**
     * Reset password using reset token.
     */
    @Transactional
    public boolean resetPassword(String resetToken, @Valids.StrongPassword String newPassword) {
        Optional<User> userOpt = userRepository.findByResetToken(resetToken);
        
        if (userOpt.isEmpty()) {
            log.warn("Invalid reset token attempted");
            return false;
        }
        
        User user = userOpt.get();
        
        // Check if token is expired
        if (user.getResetTokenExpiry() == null || 
            LocalDateTime.now().isAfter(user.getResetTokenExpiry())) {
            log.warn("Expired reset token attempted for user: {}", user.getUsername());
            return false;
        }
        
        // Update password
        user.setPasswordHash(passwordEncoder.encode(newPassword));
        user.setPasswordChangedAt(LocalDateTime.now());
        user.setResetToken(null);
        user.setResetTokenExpiry(null);
        user.setLocked(false); // Unlock account if locked
        user.resetFailedAttempts();
        
        userRepository.save(user);
        log.info("Password reset successful for user: {}", user.getUsername());
        
        return true;
    }

    /**
     * Change password for authenticated user.
     */
    @Transactional
    public boolean changePassword(String username, String oldPassword, @Valids.StrongPassword String newPassword) {
        Optional<User> userOpt = userRepository.findByUsername(username);
        
        if (userOpt.isEmpty()) {
            return false;
        }
        
        User user = userOpt.get();
        
        // Verify old password
        if (!passwordEncoder.matches(oldPassword, user.getPasswordHash())) {
            log.warn("Password change failed - incorrect old password for user: {}", username);
            return false;
        }
        
        // Update password
        user.setPasswordHash(passwordEncoder.encode(newPassword));
        user.setPasswordChangedAt(LocalDateTime.now());
        
        userRepository.save(user);
        log.info("Password changed successfully for user: {}", username);
        
        return true;
    }

    /**
     * Get user by username.
     */
    public Optional<User> getUserByUsername(String username) {
        return userRepository.findByUsername(username);
    }

    /**
     * Get user by email.
     */
    public Optional<User> getUserByEmail(String email) {
        return userRepository.findByEmail(email);
    }
}
