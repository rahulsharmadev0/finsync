package com.finsync.bankingsystem.integration.config;

import lombok.Data;

/**
 * Configuration for integration tests.
 * Contains URLs, ports, and test data for the banking system.
 */
@Data
public class TestConfig {

    // Gateway REST API Configuration
    public static final String GATEWAY_REST_BASE_URL = "http://localhost:8080";
    public static final String API_PREFIX = "/api";

    // Gateway gRPC Configuration
    public static final String GATEWAY_GRPC_HOST = "localhost";
    public static final int GATEWAY_GRPC_PORT = 9091; // SBI profile

    // Test Data - From data-sbi.sql
    public static final String TEST_CARD_NUMBER = "4532123456789001"; // CARD-001
    public static final String TEST_CARD_EXPIRY = "01/2029";
    public static final String TEST_CVV_HASH = "a665a45920422f9d417e4867efdc4fb8a04a1f3fff1fa07e998e86f7f7a27ae3";
    public static final String TEST_ATM_ID = "ATM0000001";

    // Encrypted PIN (Base64) - For testing
    // This should match the HSM encrypted PIN for card CARD-001
    public static final String TEST_ENCRYPTED_PIN = "xHdAnXAy1ZS+4Lfsi4daXZ4EHJ2JnrkrifujQtUlqo0=";

    // Test User Credentials (for API authentication)
    public static final String TEST_USERNAME = "integration_test_user";
    public static final String TEST_PASSWORD = "TestPass@123";
    public static final String TEST_EMAIL = "integration-test@example.com";

    // Test Customer Data
    public static final String TEST_CUSTOMER_FIRST_NAME = "Integration";
    public static final String TEST_CUSTOMER_LAST_NAME = "Test";
    public static final String TEST_CUSTOMER_PHONE = "9999999999";
    public static final String TEST_CUSTOMER_EMAIL = "integration-customer@test.com";

    // Test Account Data
    public static final String TEST_ACCOUNT_IFSC = "FINS0000001";
    public static final String TEST_ACCOUNT_TYPE = "SAVINGS";
    public static final double TEST_INITIAL_DEPOSIT = 100000.00; // ₹1,00,000

    // Transaction Test Amounts
    public static final double TEST_WITHDRAWAL_AMOUNT = 5000.00; // ₹5,000
    public static final double TEST_DEPOSIT_AMOUNT = 10000.00; // ₹10,000
    public static final double TEST_TRANSFER_AMOUNT = 3000.00; // ₹3,000

    // Recipient Account for Transfer (use existing account from data-sbi.sql)
    public static final String TEST_RECIPIENT_ACCOUNT_NUMBER = "1002345678901"; // ACCT-003
    public static final String TEST_RECIPIENT_IFSC = "FINS0000002";

    // Timeouts
    public static final int HTTP_TIMEOUT_SECONDS = 30;
    public static final int GRPC_TIMEOUT_SECONDS = 30;

    // Headers
    public static final String HEADER_CONTENT_TYPE = "Content-Type";
    public static final String HEADER_AUTHORIZATION = "Authorization";
    public static final String HEADER_REQUEST_ID = "X-Request-ID";
    public static final String CONTENT_TYPE_JSON = "application/json";

    private TestConfig() {
        // Utility class
    }
}
