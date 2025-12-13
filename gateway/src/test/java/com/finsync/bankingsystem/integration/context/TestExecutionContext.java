package com.finsync.bankingsystem.integration.context;

import lombok.Data;

import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.List;

/**
 * Shared execution context for integration tests.
 * Stores state across different test phases.
 */
@Data
public class TestExecutionContext {

    // Phase 1: Authentication & Onboarding
    private String accessToken;
    private String refreshToken;
    private String userId;
    private String customerId;
    private String accountId;
    private String cardId;
    private String accountNumber;

    // Phase 2: ATM Operations
    private String atmSessionToken;
    private long atmSessionExpiresAt;
    private BigDecimal initialBalance;
    private BigDecimal currentBalance;
    private String encryptedPin;
    private String newEncryptedPin;

    // Transaction IDs (for verification)
    private String withdrawalTransactionId;
    private String depositTransactionId;
    private String transferTransactionId;

    // Test execution metadata
    private long testStartTime;
    private long testEndTime;
    private List<String> errors = new ArrayList<>();
    private List<String> successes = new ArrayList<>();

    // Statistics
    private int totalTests = 0;
    private int passedTests = 0;
    private int failedTests = 0;

    public TestExecutionContext() {
        this.testStartTime = System.currentTimeMillis();
    }

    public void recordSuccess(String message) {
        successes.add(message);
        passedTests++;
        totalTests++;
    }

    public void recordError(String message) {
        errors.add(message);
        failedTests++;
        totalTests++;
    }

    public void completeTest() {
        this.testEndTime = System.currentTimeMillis();
    }

    public long getTestDurationMs() {
        return testEndTime - testStartTime;
    }

    public String getTestDurationFormatted() {
        long durationMs = getTestDurationMs();
        long seconds = durationMs / 1000;
        long ms = durationMs % 1000;
        return String.format("%d.%03ds", seconds, ms);
    }
}
