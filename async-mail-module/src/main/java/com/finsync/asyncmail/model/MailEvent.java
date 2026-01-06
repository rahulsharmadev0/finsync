package com.finsync.asyncmail.model;

import java.io.File;
import java.util.Map;

/**
 * Represents an internal mail task to be processed by the Reactor.
 */
public record MailEvent(
        String to,
        String subject,
        String body, // Pre-rendered HTML body
        File attachment // Optional
) {
}
