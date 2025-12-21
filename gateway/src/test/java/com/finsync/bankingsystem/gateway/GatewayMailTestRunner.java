package com.finsync.bankingsystem.gateway;

import com.finsync.asyncmail.model.MailConfig;
import com.finsync.asyncmail.service.EmailService;
import com.finsync.bankingsystem.gateway.core.config.AsyncMailConfig;
import org.springframework.boot.CommandLineRunner;
import org.springframework.stereotype.Component;

@Component // Uncomment to run this test
public class GatewayMailTestRunner implements CommandLineRunner {

    private final EmailService emailService;

    public GatewayMailTestRunner(EmailService emailService) {
        this.emailService = emailService;
    }

    @Override
    public void run(String... args) throws Exception {
        System.out.println("==========================================");
        System.out.println("GATEWAY MAIL INTEGRATION TEST RUNNER");
        System.out.println("==========================================");

        try {
            System.out.println("Wait for reactor to start (2s)...");
            Thread.sleep(2000);

            System.out.println("Sending test transaction alert via injected EmailService...");
            emailService.sendTransactionAlert(
                    "gateway-test@example.com",
                    "TEST_TXN",
                    "1.00 INR",
                    "100.00 INR",
                    "1234",
                    "Manual test from GatewayMailTestRunner",
                    "2025-12-21",
                    "debited from");

            System.out.println("Test email submitted. Check logs for MOCK EMAIL output.");
        } catch (Exception e) {
            e.printStackTrace();
        }
    }
}
