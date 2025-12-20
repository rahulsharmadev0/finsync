package com.finsync.bankingsystem.gateway.core.config;

import com.finsync.asyncmail.model.MailConfig;
import com.finsync.asyncmail.service.EmailService;
import com.finsync.asyncmail.service.EmailServiceImpl;
import jakarta.annotation.PreDestroy;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

@Slf4j
@Configuration
public class AsyncMailConfig {

    @Value("${mail.host:localhost}")
    private String host;

    @Value("${mail.port:2525}")
    private int port;

    @Value("${mail.username:user}")
    private String username;

    @Value("${mail.password:pass}")
    private String password;

    @Value("${mail.auth:false}")
    private boolean auth;

    @Value("${mail.starttls:false}")
    private boolean startTls;

    @Value("${mail.mock:true}") // Default to true for safety/dev
    private boolean mock;

    private EmailService emailService;

    @Bean
    public EmailService emailService() {
        log.info("Initializing Async Mail Service with mock={}", mock);
        MailConfig config = new MailConfig(host, port, username, password, auth, startTls, mock);
        this.emailService = new EmailServiceImpl(config);

        // Start the reactor
        this.emailService.start();

        return this.emailService;
    }

    @PreDestroy
    public void onDestroy() {
        if (emailService != null) {
            log.info("Stopping Async Mail Service...");
            emailService.stop();
        }
    }
}
