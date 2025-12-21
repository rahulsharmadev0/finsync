package com.finsync.asyncmail.service;

public interface EmailService extends AutoCloseable {
    /**
     * Start the async reactor. Must be called on application startup.
     * <p>
     * Initializes the background worker threads and establishes connection pools
     * if applicable.
     */
    void start();

    /**
     * Stop the async reactor. Should be called on application shutdown.
     * <p>
     * gracefully shuts down the worker threads and releases resources.
     */
    void close();

    /**
     * Sends an OTP (One-Time Password) for authentication.
     * 
     * @param to  The recipient's email address (e.g., "customer@gmail.com")
     * @param otp The 6-digit OTP code (e.g., "123456")
     *            <p>
     *            <b>Expected Result:</b> Recipient receives an email with subject
     *            "Your OTP Code" containing the code.
     */
    void sendOtp(String to, String otp);

    /**
     * Sends an OTP for PIN reset verification.
     * 
     * @param to  The recipient's email address.
     * @param otp The OTP code for resetting the PIN.
     *            <p>
     *            <b>Expected Result:</b> Recipient receives "PIN Reset Request"
     *            email.
     */
    void sendResetPin(String to, String otp);

    /**
     * Notifications the user that their card has been blocked.
     * 
     * @param to     The recipient's email address.
     * @param last4  The last 4 digits of the blocked card (e.g., "9982").
     * @param reason The reason for blocking (e.g., "Three incorrect PIN attempts").
     *               <p>
     *               <b>Expected Result:</b> Security alert email explaining the
     *               block reason.
     */
    void sendCardBlocked(String to, String last4, String reason);

    /**
     * Sends the monthly account statement as a PDF attachment.
     * 
     * @param to     The recipient's email address.
     * @param pdf    The PDF file content as a byte array.
     * @param period The statement period (e.g., "December 2025").
     *               <p>
     *               <b>Expected Result:</b> Email with subject "Account Statement:
     *               December 2025" and a PDF attachment.
     */
    void sendStatement(String to, byte[] pdf, String period);

    /**
     * Sends a real-time transaction alert (HDFC Style).
     * 
     * @param to              The recipient's email address.
     * @param transactionType The header type (e.g., "ATM WITHDRAWAL", "NEFT
     *                        CREDIT").
     * @param amount          The transaction amount with currency (e.g., "5,000.00
     *                        INR").
     * @param balance         The updated account balance (e.g., "45,000.00 INR").
     * @param accountLast4    The last 4 digits of the account (e.g., "1234").
     * @param narration       The transaction description (e.g., "ATM-1234 Mumbai"
     *                        or "NEFT-USER-NAME").
     * @param date            The transaction date (e.g., "21-DEC-2025").
     * @param action          The verb describing the flow (e.g., "debited from" or
     *                        "added to").
     *                        <p>
     *                        <b>Executive Example:</b>
     * 
     *                        <pre>
     *                        sendTransactionAlert(
     *                                "alex@example.com",
     *                                "ATM WITHDRAWAL",
     *                                "5,000.00 INR",
     *                                "25,000.00 INR",
     *                                "9982",
     *                                "ATM-1234 MG Road",
     *                                "21-DEC-2025",
     *                                "debited from");
     *                        </pre>
     * 
     *                        <b>Expected Result:</b>
     *                        "Rs. 5,000.00 INR has been successfully <b>debited
     *                        from</b> your account ending 9982..."
     */
    void sendTransactionAlert(String to, String transactionType, String amount, String balance, String accountLast4,
            String narration, String date, String action);
}
