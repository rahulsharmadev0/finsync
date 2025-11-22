package com.finsync.bankingsystem.gateway.controller;

import com.finsync.bankingsystem.gateway.domain.model.RefreshToken;
import com.finsync.bankingsystem.gateway.domain.model.User;
import com.finsync.bankingsystem.gateway.dto.common.MetaData;
import com.finsync.bankingsystem.gateway.dto.common.SuccessResponse;
import com.finsync.bankingsystem.gateway.exception.InvalidRefreshTokenException;
import com.finsync.bankingsystem.gateway.security.JwtUtil;
import com.finsync.bankingsystem.gateway.service.RefreshTokenService;
import com.finsync.bankingsystem.gateway.service.UserService;
import com.finsync.bankingsystem.gateway.validation.Valids;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.ResponseEntity;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.web.bind.annotation.*;

import java.util.Optional;
import java.util.UUID;

/**
 * Authentication controller for API access.
 * Provides endpoints for login and token generation.
 * 
 * Note: ATM authentication uses separate endpoints (/atm/auth/*)
 */
@Slf4j
@RestController
@RequestMapping("/api/auth")
@RequiredArgsConstructor
public class AuthController {

    private final JwtUtil jwtUtil;
    private final PasswordEncoder passwordEncoder;
    private final RefreshTokenService refreshTokenService;
    private final UserService userService;

    @Value("${jwt.expiration:900000}") // 15 minutes default
    private Long accessTokenExpiration;

    /**
     * Login endpoint for API access.
     * Returns both access token (short-lived) and refresh token (long-lived).
     * 
     * POST /api/auth/login
     */
    @PostMapping("/login")
        public ResponseEntity<SuccessResponse<LoginResponse>> login(
            @Valid @RequestBody LoginRequest request,
            @RequestHeader(value = "X-Request-ID", required = false) String requestId) {

        String actualRequestId = requestId != null ? requestId : UUID.randomUUID().toString();
        log.info("Login request - RequestID: {}, Username: {}", actualRequestId, request.getUsername());

        // Try database authentication first
        Optional<User> userOpt = userService.authenticateUser(request.getUsername(), request.getPassword());
        
        User user;
        if (userOpt.isPresent()) {
            // Database user authentication successful
            user = userOpt.get();
        } else {
            // Fallback to hardcoded users for backward compatibility
            String role = validateCredentials(request.getUsername(), request.getPassword());
            if (role == null) {
                log.warn("Invalid login attempt for username: {}", request.getUsername());
                return ResponseEntity.status(401).build();
            }
            
            // Create temporary user object for hardcoded users
            user = new User();
            user.setUsername(request.getUsername());
            user.setRole(role);
        }

        // Generate JWT access token (short-lived)
        String accessToken = jwtUtil.generateToken(user.getUsername(), user.getRole());
        
        // Generate refresh token (long-lived)
        RefreshToken refreshToken = refreshTokenService.createRefreshToken(user.getUsername(), user.getRole());

        LoginResponse response = LoginResponse.builder()
                .accessToken(accessToken)
                .refreshToken(refreshToken.getToken())
                .tokenType("Bearer")
                .expiresIn((int) (accessTokenExpiration / 1000)) // Convert to seconds
                .username(user.getUsername())
                .role(user.getRole())
                .build();

        MetaData metadata = MetaData.builder()
                .requestId(actualRequestId)
                .build();

        log.info("User logged in successfully: {}, role: {}", user.getUsername(), user.getRole());

        return ResponseEntity.ok(SuccessResponse.of(response, metadata));
    }

    /**
     * Validate user credentials.
     * 
     * TODO: Replace with proper user service and database lookup
     */
    private String validateCredentials(String username, String password) {
        // Hardcoded demo users
        // admin/admin123 - ADMIN role
        // teller/teller123 - TELLER role
        // customer/customer123 - CUSTOMER role
        
        if ("admin".equals(username) && "admin123".equals(password)) {
            return "ADMIN";
        } else if ("teller".equals(username) && "teller123".equals(password)) {
            return "TELLER";
        } else if ("customer".equals(username) && "customer123".equals(password)) {
            return "CUSTOMER";
        }
        
        return null;
    }

    /**
     * Get current user info (validates token).
     */
    @GetMapping("/me")
    public ResponseEntity<SuccessResponse<UserInfo>> getCurrentUser(
            @RequestHeader("Authorization") String authHeader,
            @RequestHeader(value = "X-Request-ID", required = false) String requestId) {

        String actualRequestId = requestId != null ? requestId : UUID.randomUUID().toString();
        
        String token = authHeader.substring(7); // Remove "Bearer "
        String username = jwtUtil.extractUsername(token);
        String role = jwtUtil.extractRole(token);

        UserInfo userInfo = UserInfo.builder()
                .username(username)
                .role(role)
                .build();

        MetaData metadata = MetaData.builder()
                .requestId(actualRequestId)
                .build();

        return ResponseEntity.ok(SuccessResponse.of(userInfo, metadata));
    }

    /**
     * Refresh access token using refresh token.
     * 
     * POST /api/auth/refresh
     * 
     * @param request Refresh token request
     * @return New access token
     */
    @PostMapping("/refresh")
        public ResponseEntity<SuccessResponse<RefreshResponse>> refreshToken(
            @Valid @RequestBody RefreshRequest request,
            @RequestHeader(value = "X-Request-ID", required = false) String requestId) {

        String actualRequestId = requestId != null ? requestId : UUID.randomUUID().toString();
        log.info("Token refresh request - RequestID: {}", actualRequestId);

        try {
            // Verify refresh token
            RefreshToken refreshToken = refreshTokenService.verifyRefreshToken(request.getRefreshToken());

            // Generate new access token
            String newAccessToken = jwtUtil.generateToken(refreshToken.getUsername(), refreshToken.getRole());

            RefreshResponse response = RefreshResponse.builder()
                    .accessToken(newAccessToken)
                    .tokenType("Bearer")
                    .expiresIn((int) (accessTokenExpiration / 1000))
                    .build();

            MetaData metadata = MetaData.builder()
                    .requestId(actualRequestId)
                    .build();

            log.info("Token refreshed successfully for user: {}", refreshToken.getUsername());
            return ResponseEntity.ok(SuccessResponse.of(response, metadata));

        } catch (InvalidRefreshTokenException e) {
            log.warn("Invalid refresh token attempt: {}", e.getMessage());
            return ResponseEntity.status(401).build();
        }
    }

    /**
     * Logout - revoke refresh token.
     * 
     * POST /api/auth/logout
     */
    @PostMapping("/logout")
        public ResponseEntity<SuccessResponse<LogoutResponse>> logout(
            @Valid @RequestBody LogoutRequest request,
            @RequestHeader(value = "X-Request-ID", required = false) String requestId) {

        String actualRequestId = requestId != null ? requestId : UUID.randomUUID().toString();
        log.info("Logout request - RequestID: {}", actualRequestId);

        // Revoke refresh token
        refreshTokenService.revokeRefreshToken(request.getRefreshToken());

        LogoutResponse response = new LogoutResponse("Logged out successfully");
        MetaData metadata = MetaData.builder()
                .requestId(actualRequestId)
                .build();

        return ResponseEntity.ok(SuccessResponse.of(response, metadata));
    }

    /**
     * Register a new user.
     * 
     * POST /api/auth/register
     */
    @PostMapping("/register")
        public ResponseEntity<SuccessResponse<RegisterResponse>> register(
            @Valid @RequestBody RegisterRequest request,
            @RequestHeader(value = "X-Request-ID", required = false) String requestId) {

        String actualRequestId = requestId != null ? requestId : UUID.randomUUID().toString();
        log.info("Registration request - RequestID: {}, Username: {}, Email: {}", 
                actualRequestId, request.getUsername(), request.getEmail());

        try {
            User user = userService.registerUser(
                request.getUsername(),
                request.getEmail(),
                request.getPassword(),
                request.getFirstName(),
                request.getLastName(),
                request.getRole()
            );

            RegisterResponse response = RegisterResponse.builder()
                    .userId(user.getId())
                    .username(user.getUsername())
                    .email(user.getEmail())
                    .role(user.getRole())
                    .message("Registration successful")
                    .build();

            MetaData metadata = MetaData.builder()
                    .requestId(actualRequestId)
                    .build();

            return ResponseEntity.ok(SuccessResponse.of(response, metadata));

        } catch (IllegalArgumentException e) {
            log.warn("Registration failed: {}", e.getMessage());
            return ResponseEntity.status(400).build();
        }
    }

    /**
     * Initiate password reset - sends reset token.
     * 
     * POST /api/auth/forgot-password
     */
    @PostMapping("/forgot-password")
        public ResponseEntity<SuccessResponse<ForgotPasswordResponse>> forgotPassword(
            @Valid @RequestBody ForgotPasswordRequest request,
            @RequestHeader(value = "X-Request-ID", required = false) String requestId) {

        String actualRequestId = requestId != null ? requestId : UUID.randomUUID().toString();
        log.info("Password reset request - RequestID: {}, Email: {}", actualRequestId, request.getEmail());

        String resetToken = userService.initiatePasswordReset(request.getEmail());

        // Always return success to prevent email enumeration
        ForgotPasswordResponse response = new ForgotPasswordResponse(
            "If the email exists, a password reset link has been sent",
            resetToken // In production, don't return token - send via email
        );

        MetaData metadata = MetaData.builder()
                .requestId(actualRequestId)
                .build();

        return ResponseEntity.ok(SuccessResponse.of(response, metadata));
    }

    /**
     * Reset password using reset token.
     * 
     * POST /api/auth/reset-password
     */
    @PostMapping("/reset-password")
        public ResponseEntity<SuccessResponse<ResetPasswordResponse>> resetPassword(
            @Valid @RequestBody ResetPasswordRequest request,
            @RequestHeader(value = "X-Request-ID", required = false) String requestId) {

        String actualRequestId = requestId != null ? requestId : UUID.randomUUID().toString();
        log.info("Password reset confirmation - RequestID: {}, Token: {}...", 
                actualRequestId, request.getResetToken().substring(0, 8));

        try {
            boolean success = userService.resetPassword(request.getResetToken(), request.getNewPassword());

            if (success) {
                ResetPasswordResponse response = new ResetPasswordResponse("Password reset successful");
                MetaData metadata = MetaData.builder()
                        .requestId(actualRequestId)
                        .build();

                return ResponseEntity.ok(SuccessResponse.of(response, metadata));
            } else {
                return ResponseEntity.status(400).build();
            }

        } catch (IllegalArgumentException e) {
            log.warn("Password reset failed: {}", e.getMessage());
            return ResponseEntity.status(400).build();
        }
    }

    /**
     * Change password for authenticated user.
     * 
     * POST /api/auth/change-password
     */
    @PostMapping("/change-password")
        public ResponseEntity<SuccessResponse<ChangePasswordResponse>> changePassword(
            @Valid @RequestBody ChangePasswordRequest request,
            @RequestHeader("Authorization") String authHeader,
            @RequestHeader(value = "X-Request-ID", required = false) String requestId) {

        String actualRequestId = requestId != null ? requestId : UUID.randomUUID().toString();
        
        String token = authHeader.substring(7); // Remove "Bearer "
        String username = jwtUtil.extractUsername(token);

        log.info("Password change request - RequestID: {}, Username: {}", actualRequestId, username);

        try {
            boolean success = userService.changePassword(
                username,
                request.getOldPassword(),
                request.getNewPassword()
            );

            if (success) {
                ChangePasswordResponse response = new ChangePasswordResponse("Password changed successfully");
                MetaData metadata = MetaData.builder()
                        .requestId(actualRequestId)
                        .build();

                return ResponseEntity.ok(SuccessResponse.of(response, metadata));
            } else {
                return ResponseEntity.status(400).build();
            }

        } catch (IllegalArgumentException e) {
            log.warn("Password change failed: {}", e.getMessage());
            return ResponseEntity.status(400).build();
        }
    }

    // DTOs

    @Data
    @NoArgsConstructor
    @AllArgsConstructor
    public static class LoginRequest {
        @NotBlank
        private String username;
        @NotBlank
        private String password;
    }

    @Data
    @Builder
    @NoArgsConstructor
    @AllArgsConstructor
    public static class LoginResponse {
        private String accessToken;
        private String refreshToken;
        private String tokenType;
        private Integer expiresIn;
        private String username;
        private String role;
    }

    @Data
    @Builder
    @NoArgsConstructor
    @AllArgsConstructor
    public static class UserInfo {
        private String username;
        private String role;
    }

    @Data
    @NoArgsConstructor
    @AllArgsConstructor
    public static class RefreshRequest {
        @NotBlank
        private String refreshToken;
    }

    @Data
    @Builder
    @NoArgsConstructor
    @AllArgsConstructor
    public static class RefreshResponse {
        private String accessToken;
        private String tokenType;
        private Integer expiresIn;
    }

    @Data
    @NoArgsConstructor
    @AllArgsConstructor
    public static class LogoutRequest {
        @NotBlank
        private String refreshToken;
    }

    @Data
    @NoArgsConstructor
    @AllArgsConstructor
    public static class LogoutResponse {
        private String message;
    }

    @Data
    @NoArgsConstructor
    @AllArgsConstructor
    public static class RegisterRequest {
        @NotBlank
        private String username;
        @NotBlank
        @Valids.Email
        private String email;
        @Valids.StrongPassword
        private String password;
        @NotBlank
        private String firstName;
        @NotBlank
        private String lastName;
        private String role; // Optional, defaults to CUSTOMER
    }

    @Data
    @Builder
    @NoArgsConstructor
    @AllArgsConstructor
    public static class RegisterResponse {
        private String userId;
        private String username;
        private String email;
        private String role;
        private String message;
    }

    @Data
    @NoArgsConstructor
    @AllArgsConstructor
    public static class ForgotPasswordRequest {
        @NotBlank
        @Valids.Email
        private String email;
    }

    @Data
    @NoArgsConstructor
    @AllArgsConstructor
    public static class ForgotPasswordResponse {
        private String message;
        private String resetToken; // For dev/testing only - remove in production
    }

    @Data
    @NoArgsConstructor
    @AllArgsConstructor
    public static class ResetPasswordRequest {
        @NotBlank
        private String resetToken;
        @Valids.StrongPassword
        private String newPassword;
    }

    @Data
    @NoArgsConstructor
    @AllArgsConstructor
    public static class ResetPasswordResponse {
        private String message;
    }

    @Data
    @NoArgsConstructor
    @AllArgsConstructor
    public static class ChangePasswordRequest {
        @NotBlank
        private String oldPassword;
        @Valids.StrongPassword
        private String newPassword;
    }

    @Data
    @NoArgsConstructor
    @AllArgsConstructor
    public static class ChangePasswordResponse {
        private String message;
    }
}
