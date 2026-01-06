package com.finsync.asyncmail.core;

import com.finsync.asyncmail.model.MailEvent;

import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicBoolean;

/**
 * Asynchronous Event Reactor.
 * Uses a Thread Pool to consume mail events and dispatch them via SmtpClient in
 * parallel.
 * This ensures the calling thread is never blocked and multiple emails can be
 * sent efficiently.
 */
public class MailReactor {

    private final SmtpClient smtpClient;
    private final AtomicBoolean running = new AtomicBoolean(false);
    private ExecutorService executor;
    private static final int PARALLELISM = 10; // Allow 10 concurrent sends

    public MailReactor(SmtpClient smtpClient) {
        this.smtpClient = smtpClient;
    }

    public synchronized void start() {
        if (running.get())
            return;
        running.set(true);
        // Create a fixed thread pool for parallel SMTP sending
        this.executor = Executors.newFixedThreadPool(PARALLELISM, r -> {
            Thread t = new Thread(r, "async-mail-worker");
            t.setDaemon(true);
            return t;
        });
    }

    public void submit(MailEvent event) {
        if (!running.get()) {
            throw new IllegalStateException("MailReactor is not running");
        }
        executor.submit(() -> process(event));
    }

    public synchronized void shutdown() {
        running.set(false);
        if (executor != null) {
            executor.shutdown();
            try {
                if (!executor.awaitTermination(5, TimeUnit.SECONDS)) {
                    executor.shutdownNow();
                }
            } catch (InterruptedException e) {
                executor.shutdownNow();
                Thread.currentThread().interrupt();
            }
        }
    }

    private void process(MailEvent event) {
        try {
            // Emulate processing or logging before sending
            System.out.println("[Thread-" + Thread.currentThread().threadId() + "] Processing mail for: " + event.to());
            smtpClient.send(event);
            System.out.println("[Thread-" + Thread.currentThread().threadId() + "] Mail sent to: " + event.to());
        } catch (Exception e) {
            System.err.println("[Thread-" + Thread.currentThread().threadId() + "] Failed to send mail to: "
                    + event.to() + ". Error: " + e.getMessage());
        } finally {
            // Cleanup attachment if it was a temp file
            if (event.attachment() != null && event.attachment().exists()) {
                try {
                    boolean deleted = event.attachment().delete();
                    if (!deleted) {
                        System.err.println("Failed to delete temp attachment: " + event.attachment().getAbsolutePath());
                    }
                } catch (Exception ignored) {
                    // Ignore deletion errors
                }
            }
        }
    }
}
