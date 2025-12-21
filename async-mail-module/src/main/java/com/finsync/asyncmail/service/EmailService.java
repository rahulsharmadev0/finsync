package com.finsync.asyncmail.service;

public interface EmailService extends AutoCloseable {
    /**
     * Start the async reactor. Must be called on application startup.
     */
    void start();

    /**
     * Stop the async reactor. Should be called on application shutdown.
     */
    void close();

    void sendOtp(String to, String otp);

    void sendResetPin(String to, String otp);

    void sendCardBlocked(String to, String last4, String reason);

    void sendStatement(String to, byte[] pdf, String period);

    void sendTransactionAlert(String to, String transactionType, String amount, String balance, String accountLast4,
            String narration, String date, String action);
}
