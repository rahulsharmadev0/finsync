package com.finsync.bankingsystem.gateway.integration.mail;

import com.finsync.asyncmail.service.EmailService;
import com.finsync.bankingsystem.gateway.core.util.Loggable;
import jakarta.annotation.PostConstruct;
import jakarta.annotation.PreDestroy;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;

/**
 * Mail Client - Integration adapter for the async-mail-module.
 * 
 * Provides a gateway-specific facade over the EmailService, isolating
 * business logic from the external mail module implementation.
 * 
 * Features:
 * - Automatic lifecycle management (start/stop)
 * - Logging with parameter masking for sensitive data
 * - Domain-specific method naming for banking context
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class MailClient {

    private final EmailService emailService;

    @PostConstruct
    public void initialize() {
        log.info("Starting async mail service...");
        emailService.start();
        log.info("Async mail service started");
    }

    @PreDestroy
    public void shutdown() {
        log.info("Stopping async mail service...");
        emailService.close();
        log.info("Async mail service stopped");
    }

    // ==================== OTP & PIN Operations ====================

    /**
     * Send OTP for authentication/verification.
     * 
     * @param email Recipient email address
     * @param otp   One-time password to send
     */
    @Loggable(maskedParams = { "otp" })
    public void sendOtpEmail(String email, String otp) {
        emailService.sendOtp(email, otp);
    }

    /**
     * Send PIN reset confirmation email.
     * 
     * @param email Recipient email address
     * @param otp   OTP for PIN reset verification
     */
    @Loggable(maskedParams = { "otp" })
    public void sendPinResetEmail(String email, String otp) {
        emailService.sendResetPin(email, otp);
    }

    // ==================== Card Notifications ====================

    /**
     * Send card blocked notification.
     * 
     * @param email  Recipient email address
     * @param last4  Last 4 digits of card number
     * @param reason Reason for blocking
     */
    @Loggable
    public void sendCardBlockedNotification(String email, String last4, String reason) {
        emailService.sendCardBlocked(email, last4, reason);
    }

    // ==================== Transaction Notifications ====================

    /**
     * Send transaction alert email.
     * 
     * @param email           Recipient email address
     * @param transactionType Type of transaction (DEBIT, CREDIT, TRANSFER, etc.)
     * @param amount          Transaction amount
     * @param balance         Account balance after transaction
     * @param details         Additional transaction details
     */
    @Loggable
    public void sendTransactionAlert(String email, String transactionType, String amount, String balance,
            String accountLast4, String narration, String date, String action) {
        emailService.sendTransactionAlert(email, transactionType, amount, balance, accountLast4, narration, date,
                action);
    }

    // ==================== Statement Operations ====================

    /**
     * Send account statement as PDF attachment.
     * 
     * @param email  Recipient email address
     * @param pdf    PDF content as byte array
     * @param period Statement period (e.g., "January 2025")
     */
    @Loggable(maskedParams = { "pdf" })
    public void sendAccountStatement(String email, byte[] pdf, String period) {
        emailService.sendStatement(email, pdf, period);
    }

}
