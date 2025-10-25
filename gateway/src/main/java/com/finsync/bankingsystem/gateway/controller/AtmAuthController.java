package com.finsync.bankingsystem.gateway.controller;

import com.finsync.bankingsystem.gateway.dto.AuthInitDto.*;
import com.finsync.bankingsystem.gateway.dto.PinVerificationDto.*;
import com.finsync.bankingsystem.gateway.dto.SessionEndDto.*;
import com.finsync.bankingsystem.gateway.service.AtmAuthService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import jakarta.servlet.http.HttpServletRequest;

/**
 * REST Controller for ATM authentication operations.
 * Handles card validation, PIN verification, and session management.
 */
@Slf4j
@RestController
@RequestMapping("/atm/auth")
@RequiredArgsConstructor
public class AtmAuthController {
    
    private final AtmAuthService atmAuthService;
    
    /**
     * Step 1: Initialize authentication - validate card details.
     * POST /atm/auth/init
     */
    @PostMapping("/init")
    public ResponseEntity<?> initAuth(
            @RequestBody AuthInitRequest request,
            @RequestHeader(value = "X-ATM-Cert-Serial", required = false) String certSerial,
            HttpServletRequest httpRequest) {
        
        try {
            log.info("Auth init endpoint called: atmId={}", request.getAtmId());
            
            AuthInitResponse response = atmAuthService.initAuth(request, certSerial);
            return ResponseEntity.ok(response);
            
        } catch (Exception e) {
            log.error("Auth init failed", e);
            return ResponseEntity
                .status(HttpStatus.BAD_REQUEST)
                .body(new ErrorResponse("AUTH_FAILED", e.getMessage()));
        }
    }
    
    /**
     * Step 2: Verify PIN and create session.
     * POST /atm/auth/pin
     */
    @PostMapping("/pin")
    public ResponseEntity<?> verifyPin(
            @RequestBody PinVerificationRequest request,
            @RequestHeader(value = "X-ATM-Cert-Serial", required = false) String certSerial,
            HttpServletRequest httpRequest) {
        
        try {
            log.info("PIN verification endpoint called: atmId={}", request.getAtmId());
            
            // Extract TLS session info (in production, these would come from mTLS context)
            String tlsSessionId = httpRequest.getSession().getId();
            String certThumbprint = certSerial != null ? certSerial : "DUMMY_THUMBPRINT";
            
            PinVerificationResponse response = atmAuthService.verifyPin(request, tlsSessionId, certThumbprint);
            return ResponseEntity.ok(response);
            
        } catch (Exception e) {
            log.error("PIN verification failed", e);
            return ResponseEntity
                .status(HttpStatus.UNAUTHORIZED)
                .body(new ErrorResponse("PIN_VERIFICATION_FAILED", e.getMessage()));
        }
    }
    
    /**
     * End session.
     * POST /atm/session/end
     */
    @PostMapping("/session/end")
    public ResponseEntity<?> endSession(
            @RequestBody SessionEndRequest request,
            @RequestHeader(value = "Idempotency-Key", required = false) String idempotencyKey) {
        
        try {
            log.info("Session end endpoint called: sessionToken={}, atmId={}", 
                request.getSessionToken(), request.getAtmId());
            
            atmAuthService.endSession(request.getSessionToken(), request.getAtmId());
            
            SessionEndResponse response = SessionEndResponse.builder()
                .status("SESSION_CLOSED")
                .message("Session ended successfully")
                .build();
            
            return ResponseEntity.ok(response);
            
        } catch (Exception e) {
            log.error("Session end failed", e);
            return ResponseEntity
                .status(HttpStatus.BAD_REQUEST)
                .body(new ErrorResponse("SESSION_END_FAILED", e.getMessage()));
        }
    }
    
    /**
     * Error response DTO
     */
    private record ErrorResponse(String error, String message) {}
}
