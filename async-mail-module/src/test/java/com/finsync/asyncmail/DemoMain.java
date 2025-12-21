package com.finsync.asyncmail;

import com.finsync.asyncmail.model.MailConfig;
import com.finsync.asyncmail.service.EmailService;
import com.finsync.asyncmail.service.EmailServiceImpl;

public class DemoMain {
    public static void main(String[] args) throws InterruptedException {
        System.out.println("Starting Async Mail Demo...");

        // Use a dummy config - connection will fail but Reactor should handle it
        // gracefully. UPDATED: Using mock=true to verify mock mode.
        MailConfig config = new MailConfig("localhost", 2525, "user", "pass", false, false);
        EmailService emailService = new EmailServiceImpl(config);

        emailService.start();

        System.out.println("Dispatching batch of emails...");

        for (int i = 0; i < 2; i++) {
            emailService.sendOtp("user" + i + "@example.com", "12345" + i);
        }
        emailService.sendResetPin("urgent@example.com", "9999");

        System.out.println("Testing Transaction Alert...");
        emailService.sendTransactionAlert("customer@example.com", "WITHDRAWAL", "5000.00 INR", "45000.00 INR",
                "9982", "ATM Withdrawal at MG Road", "21-DEC-2025", "debited from");

        System.out.println("Emails dispatched to queue. Main thread continuing...");

        // Wait specifically to allow async worker to pick up tasks and log errors
        Thread.sleep(2000);

        emailService.close();
        System.out.println("Demo finished.");
    }
}
