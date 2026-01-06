package com.finsync.bankingsystem.gateway.atm.execution.steps;

import com.finsync.bankingsystem.gateway.core.executor.Result;
import com.finsync.bankingsystem.gateway.atm.execution.AtmExecutionContext;
import com.finsync.bankingsystem.gateway.core.executor.Step;
import com.finsync.bankingsystem.gateway.domain.entity.Account;
import com.finsync.bankingsystem.gateway.domain.entity.Card;
import com.finsync.bankingsystem.gateway.domain.entity.Customer;
import com.finsync.bankingsystem.gateway.domain.repository.AccountRepository;
import com.finsync.bankingsystem.gateway.domain.repository.CardRepository;
import com.finsync.bankingsystem.gateway.domain.repository.CustomerRepository;
import com.finsync.bankingsystem.gateway.integration.mail.MailClient;
import com.finsync.bankingsystem.gateway.core.executor.FailureDetail;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.scheduling.annotation.Async;
import org.springframework.stereotype.Component;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;

/**
 * Send Transaction Alert Email Step.
 * 
 * Sends async email alert after successful transaction
 * (Withdrawal/Deposit/Transfer).
 * Email sending doesn't block transaction response - failures logged only.
 * 
 * NOTE: Requires context to have: userEmail, amount, updatedBalance,
 * accountNumber, transactionType.
 * Fix: Now fetches email from DB (Account -> Customer) if missing in context.
 */
@Slf4j
@Component
@RequiredArgsConstructor
public class SendTransactionAlertStep implements Step<AtmExecutionContext, Void> {

    private static final org.slf4j.Logger log = org.slf4j.LoggerFactory.getLogger(SendTransactionAlertStep.class);

    private final MailClient mailClient;
    private final AccountRepository accountRepository;
    private final CardRepository cardRepository;
    private final CustomerRepository customerRepository;

    private static final DateTimeFormatter DATE_FORMATTER = DateTimeFormatter.ofPattern("dd-MMM-yyyy");

    @Override
    public Result<Void> execute(AtmExecutionContext context) {
        // Email sending is async and should not block transaction response
        sendTransactionAlertAsync(context);
        return Result.success(null);
    }

    /**
     * Send transaction alert email asynchronously.
     * Failures are logged but do not propagate to caller.
     */
    @Async
    protected void sendTransactionAlertAsync(AtmExecutionContext context) {
        try {
            String email = fetchUserEmail(context);
            if (email == null || email.isBlank()) {
                log.debug("No email found for txn: {}, skipping alert", context.getExecutionId());
                return;
            }

            String transactionType = determineTransactionType(context);
            String action = determineAction(context);

            BigDecimal amount = context.get("amount");
            // Validation: Some transactions might not have amount (e.g. non-monetary,
            // though this step implies alert)
            if (amount == null)
                return;

            BigDecimal balance = context.get("updatedBalance"); // Might be null for some flows
            String balanceStr = (balance != null) ? balance + " INR" : "Available";

            String accountNumber = context.get("accountNumber");
            if (accountNumber == null)
                accountNumber = fetchAccountNumber(context);

            String accountLast4 = getAccountLast4(accountNumber);
            String narration = buildNarration(context);
            String date = LocalDateTime.now().format(DATE_FORMATTER);

            log.info("Sending transaction alert email: type={}, account={}, amount={}",
                    transactionType, accountLast4, amount);

            mailClient.sendTransactionAlert(
                    email,
                    transactionType,
                    amount + " INR",
                    balanceStr,
                    accountLast4,
                    narration,
                    date,
                    action);

            log.info("Transaction alert email sent successfully: account={}", accountLast4);

        } catch (Exception e) {
            log.error("Failed to send transaction alert email for txn: {}", context.getExecutionId(), e);
        }
    }

    private String fetchUserEmail(AtmExecutionContext context) {
        String email = context.get("userEmail");
        if (email != null)
            return email;

        Account account = fetchAccountEntity(context);
        if (account != null && account.getCustomerId() != null) {
            return customerRepository.findById(account.getCustomerId())
                    .map(Customer::getEmail)
                    .orElse(null);
        }
        return null;
    }

    private Account fetchAccountEntity(AtmExecutionContext context) {
        String accountId = context.get("accountId");
        if (accountId != null) {
            return accountRepository.findById(accountId).orElse(null);
        }

        String cardNumber = context.get("cardNumber");
        if (cardNumber != null) {
            Card card = cardRepository.findByCardNumber(cardNumber).orElse(null);
            if (card != null) {
                return accountRepository.findById(card.getAccountId()).orElse(null);
            }
        }
        return null;
    }

    private String fetchAccountNumber(AtmExecutionContext context) {
        Account account = fetchAccountEntity(context);
        if (account != null)
            return account.getAccountNumber();
        return "****";
    }

    private String determineTransactionType(AtmExecutionContext context) {
        String txnType = context.get("transactionType");
        if (txnType == null)
            return "TRANSACTION";
        return switch (txnType.toUpperCase()) {
            case "WITHDRAWAL" -> "ATM WITHDRAWAL";
            case "DEPOSIT" -> "ATM DEPOSIT";
            case "TRANSFER" -> "FUND TRANSFER";
            default -> txnType.toUpperCase();
        };
    }

    private String determineAction(AtmExecutionContext context) {
        String txnType = context.get("transactionType");
        if (txnType == null)
            return "processed in";
        return switch (txnType.toUpperCase()) {
            case "WITHDRAWAL", "TRANSFER" -> "debited from";
            case "DEPOSIT" -> "credited to";
            default -> "processed in";
        };
    }

    private String buildNarration(AtmExecutionContext context) {
        String atmId = context.getAtmId();
        String txnType = context.get("transactionType");

        if ("TRANSFER".equalsIgnoreCase(txnType)) {
            String receiverAccount = context.get("receiverAccountNumber");
            return "TO A/C " + (receiverAccount != null ? getAccountLast4(receiverAccount) : "****");
        }

        return "ATM-" + (atmId != null ? atmId : "UNKNOWN");
    }

    private String getAccountLast4(String accountNumber) {
        if (accountNumber == null || accountNumber.length() < 4) {
            return "****";
        }
        return accountNumber.substring(accountNumber.length() - 4);
    }

    @Override
    public Result<Void> compensate(AtmExecutionContext context, Void outcome, FailureDetail failure) {
        // No compensation needed
        return Result.success(null);
    }
}
