package com.finsync.asyncmail.model;

/**
 * Configuration for SMTP connection.
 * Framework-agnostic POJO.
 */
public record MailConfig(
        String host,
        int port,
        String username,
        String password,
        boolean auth,
        boolean startTls,
        boolean mock) {
    // Factory method for Gmail defaults
    public static MailConfig gmail(String username, String password) {
        return new MailConfig("smtp.gmail.com", 587, username, password, true, true, false);
    }
}
