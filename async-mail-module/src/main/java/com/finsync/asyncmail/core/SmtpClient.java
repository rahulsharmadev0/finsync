package com.finsync.asyncmail.core;

import com.finsync.asyncmail.model.MailConfig;
import com.finsync.asyncmail.model.MailEvent;
import jakarta.mail.*;
import jakarta.mail.internet.InternetAddress;
import jakarta.mail.internet.MimeBodyPart;
import jakarta.mail.internet.MimeMessage;
import jakarta.mail.internet.MimeMultipart;

import java.io.IOException;
import java.util.Properties;

/**
 * Low-level SMTP client using Jakarta Mail.
 * Handles the actual network I/O for sending emails.
 */
public class SmtpClient {

    private final MailConfig config;
    private final Session session;

    public SmtpClient(MailConfig config) {
        this.config = config;
        this.session = createSession();
    }

    private Session createSession() {
        Properties props = new Properties();
        props.put("mail.smtp.auth", String.valueOf(config.auth()));
        props.put("mail.smtp.starttls.enable", String.valueOf(config.startTls()));
        props.put("mail.smtp.host", config.host());
        props.put("mail.smtp.port", String.valueOf(config.port()));
        props.put("mail.smtp.ssl.trust", config.host());

        if (config.auth()) {
            return Session.getInstance(props, new Authenticator() {
                @Override
                protected PasswordAuthentication getPasswordAuthentication() {
                    return new PasswordAuthentication(config.username(), config.password());
                }
            });
        }
        return Session.getInstance(props);
    }

    public void send(MailEvent event) throws MessagingException, IOException {
        if (config.mock()) {
            System.out.println("================= MOCK EMAIL SENT =================");
            System.out.println("To: " + event.to());
            System.out.println("Subject: " + event.subject());
            System.out.println("Body Snippet: "
                    + (event.body().length() > 100 ? event.body().substring(0, 100) + "..." : event.body()));
            if (event.attachment() != null) {
                System.out.println("Attachment: " + event.attachment().getName());
            }
            System.out.println("==================================================");
            return;
        }

        Message message = new MimeMessage(session);
        message.setFrom(new InternetAddress(config.username()));
        message.setRecipients(Message.RecipientType.TO, InternetAddress.parse(event.to()));
        message.setSubject(event.subject());

        // Body
        MimeBodyPart mimeBodyPart = new MimeBodyPart();
        mimeBodyPart.setContent(event.body(), "text/html; charset=utf-8");

        Multipart multipart = new MimeMultipart();
        multipart.addBodyPart(mimeBodyPart);

        // Attachment
        if (event.attachment() != null) {
            MimeBodyPart attachmentBodyPart = new MimeBodyPart();
            attachmentBodyPart.attachFile(event.attachment());
            multipart.addBodyPart(attachmentBodyPart);
        }

        message.setContent(multipart);

        Transport.send(message);
    }
}
