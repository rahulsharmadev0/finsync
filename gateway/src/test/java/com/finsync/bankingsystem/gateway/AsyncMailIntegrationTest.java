package com.finsync.bankingsystem.gateway;

import com.finsync.asyncmail.service.EmailService;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.ActiveProfiles;

import static org.assertj.core.api.Assertions.assertThat;

@SpringBootTest
@ActiveProfiles("test")
class AsyncMailIntegrationTest {

    @Autowired
    private EmailService emailService;

    @Test
    void testSendTransactionAlert() throws InterruptedException {
        System.out.println("==========================================");
        System.out.println("ASYNC MAIL INTEGRATION TEST");
        System.out.println("==========================================");

        assertThat(emailService).isNotNull();

        // Wait for reactor to start (just in case)
        Thread.sleep(1000);

        System.out.println("Sending test transaction alert...");
        emailService.sendTransactionAlert(
                "integration-test@example.com",
                "TEST_TXN",
                "500.00 INR",
                "1500.00 INR",
                "5678",
                "Integration Test from JUnit",
                "2025-12-21",
                "added to");

        System.out.println("Test email submitted. Check logs for MOCK EMAIL output.");

        // Allow some time for the async thread to process and print
        Thread.sleep(2000);
    }
}
