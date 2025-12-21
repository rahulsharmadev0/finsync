# Async Mail Module

A lightweight, framework-free, and asynchronous email dispatching library designed for high-performance banking applications. This module isolates email delivery from the main application flow using a producer-consumer pattern.

## 🚀 Features

- **Asynchronous Processing**: Uses a background worker thread (`MailReactor`) to handle email delivery without blocking the main thread.
- **Framework Agnostic**: Pure Java implementation with minimal dependencies (only `jakarta.mail`). Can be used in Spring Boot, plain Java SE, or Jakarta EE.
- **Template Engine**: Includes a lightweight, zero-dependency token-based template engine for dynamic HTML emails.
- **Connection Pooling**: Supports SMTP connection configuration (though currently implemented as a simple client).
- **Type-Safe API**: Provides the `EmailService` interface for banking-specific notifications (OTP, Statements, Alerts).

## 📦 Dependencies

This module depends only on the Jakarta Mail API and implementation:

```xml
<dependency>
    <groupId>jakarta.mail</groupId>
    <artifactId>jakarta.mail-api</artifactId>
    <version>2.1.3</version>
</dependency>
<dependency>
    <groupId>org.eclipse.angus</groupId>
    <artifactId>angus-mail</artifactId>
    <version>2.0.3</version>
    <scope>runtime</scope>
</dependency>
```

## ⚙️ Configuration

Use the `MailConfig` class to configure the SMTP server settings.

```java
import com.finsync.asyncmail.model.MailConfig;

// (host, port, username, password, authEnabled, tlsEnabled)
// Last parameter 'mock' = true prevents actual network calls for testing
MailConfig config = new MailConfig(
    "smtp.example.com",
    587,
    "user@example.com",
    "password",
    true,
    true,
    false // set true for MOCK mode
);
```

## 🛠️ Usage

### 1. Initialization

Create an instance of `EmailService` (implementation `EmailServiceImpl`) and start the repo.

```java
import com.finsync.asyncmail.service.EmailService;
import com.finsync.asyncmail.service.EmailServiceImpl;

EmailService emailService = new EmailServiceImpl(config);

// IMPORTANT: Start the background reactor
emailService.start();

// On shutdown
Runtime.getRuntime().addShutdownHook(new Thread(() -> emailService.close()));
```

### 2. Sending Emails

The service provides high-level methods for common banking scenarios.

#### Transaction Alert (HDFC Style)

```java
emailService.sendTransactionAlert(
    "customer@example.com",
    "ATM WITHDRAWAL",     // Transaction Type header
    "5,000.00 INR",       // Amount
    "45,000.00 INR",      // Updated Balance
    "9982",               // Last 4 digits of account
    "ATM-1234 MG Road",   // Narration
    "21-DEC-2025",        // Date
    "debited from"        // Action (debited from / added to)
);
```

#### OTP

```java
emailService.sendOtp("customer@example.com", "123456");
```

#### Account Statement

```java
byte[] pdfContent = ...; // Generate PDF bytes
emailService.sendStatement("customer@example.com", pdfContent, "December 2025");
```

## 📝 Templates

Templates are located in `src/main/resources/templates/`. The engine supports `{{variable}}` substitution.

**Example `transaction-alert.html`:**

```html
<p>
  Rs. {{amount}} has been successfully {{action}} your account ending
  {{accountLast4}} from {{narration}} on {{date}}.
</p>
```

## 🏗️ Architecture

1.  **Client Call**: Application calls `emailService.sendX()`.
2.  **Rendering**: `TemplateEngine` renders the HTML body immediately on the calling thread.
3.  **Queueing**: A `MailEvent` is created and submitted to the `MailReactor`'s blocking queue.
4.  **Processing**: The background `Reactor` thread picks up the event.
5.  **Sending**: `SmtpClient` sends the email via Jakarta Mail.

If the reactor queue is full or processing fails, errors are logged, but the main application flow remains unaffected.
