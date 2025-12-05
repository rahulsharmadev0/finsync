package com.finsync.asyncmail;

import com.finsync.asyncmail.model.MailConfig;
import com.finsync.asyncmail.service.EmailService;
import com.finsync.asyncmail.service.EmailServiceImpl;

public class DemoMain {
    public static void main(String[] args) throws InterruptedException {
        System.out.println("Starting Async Mail Demo...");

        // Use a dummy config - connection will fail but Reactor should handle it
        // gracefully
        MailConfig config = new MailConfig("localhost", 2525, "user", "pass", false, false);
        EmailService emailService = new EmailServiceImpl(config);

        emailService.start();

        System.out.println("Dispatching batch of emails...");

        for (int i = 0; i < 5; i++) {
            emailService.sendOtp("user" + i + "@example.com", "12345" + i);
        }
        emailService.sendResetPin("urgent@example.com", "9999");

        System.out.println("Emails dispatched to queue. Main thread continuing...");

        // Wait specifically to allow async worker to pick up tasks and log errors
        Thread.sleep(2000);

        emailService.stop();
        System.out.println("Demo finished.");
    }
}
