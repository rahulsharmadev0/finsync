package com.finsync.bankingsystem.gateway.atm.execution.steps;

import com.finsync.bankingsystem.gateway.atm.dto.MiniStatementDto;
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
import com.finsync.bankingsystem.gateway.integration.pdf.PdfClient;
import com.finsync.bankingsystem.gateway.core.executor.FailureDetail;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.scheduling.annotation.Async;
import org.springframework.stereotype.Component;

@Slf4j
@Component
@RequiredArgsConstructor
public class SendMiniStatementEmailStep implements Step<AtmExecutionContext, Void> {

    private static final org.slf4j.Logger log = org.slf4j.LoggerFactory.getLogger(SendMiniStatementEmailStep.class);

    private final PdfClient pdfClient;
    private final MailClient mailClient;
    private final AccountRepository accountRepository;
    private final CardRepository cardRepository;
    private final CustomerRepository customerRepository;

    @Override
    public Result<Void> execute(AtmExecutionContext context) {
        // Async execution to not block the ATM response
        processMiniStatementEmailAsync(context);
        return Result.success(null);
    }

    @Async
    protected void processMiniStatementEmailAsync(AtmExecutionContext context) {
        try {
            MiniStatementDto.ResponseDto response = context.get("miniStatementResponse");
            if (response == null || !response.isSuccess()) {
                log.warn("No valid mini statement response found in context for txn: {}", context.getExecutionId());
                return;
            }

            Account account = fetchAccountEntity(context);
            if (account == null) {
                log.warn("Account not found for txn: {}, skipping mini statement", context.getExecutionId());
                return;
            }

            // Fetch Customer
            Customer customer = customerRepository.findById(account.getCustomerId()).orElse(null);
            if (customer == null || customer.getEmail() == null || customer.getEmail().isBlank()) {
                log.warn("Customer/Email not found for txn: {}, skipping", context.getExecutionId());
                return;
            }

            String email = customer.getEmail();
            String accountHolderName = customer.getFirstName() + " " + customer.getLastName();
            String accountType = (account.getAccountType() != null) ? account.getAccountType().toString() : "SAVINGS";
            String branch = "FinSync Branch"; // Placeholder
            String ifsc = (account.getIfscCode() != null) ? account.getIfscCode() : "FINS0000";

            // Extract days_ago from context (default to 30 if not provided)
            Integer daysAgo = context.get("daysAgo");
            if (daysAgo == null || daysAgo <= 0) {
                daysAgo = 30;
            }

            // Generate PDF
            byte[] pdfBytes = pdfClient.generateMiniStatementPdf(
                    account.getAccountNumber(),
                    accountHolderName,
                    accountType,
                    branch,
                    ifsc,
                    response.getTransactions(),
                    daysAgo);

            // Send Email with dynamic subject
            String emailSubject = String.format("Mini Statement - Last %d Days", daysAgo);
            mailClient.sendAccountStatement(email, pdfBytes, emailSubject);

            log.info("Mini statement email sent successfully to: {}", maskEmail(email));

        } catch (Exception e) {
            log.error("Failed to send mini statement email for txn: {}", context.getExecutionId(), e);
        }
    }

    private Account fetchAccountEntity(AtmExecutionContext context) {
        // Try getting Account ID
        String accountId = context.get("accountId");
        if (accountId != null) {
            return accountRepository.findById(accountId).orElse(null);
        }

        // Try getting Card Number
        String cardNumber = context.get("cardNumber");
        if (cardNumber != null) {
            Card card = cardRepository.findByCardNumber(cardNumber).orElse(null);
            if (card != null) {
                return accountRepository.findById(card.getAccountId()).orElse(null);
            }
        }
        return null;
    }

    private String maskEmail(String email) {
        if (email == null || email.length() < 4)
            return email;
        return email.replaceAll("(^[^@]{3}|(?!^)\\G)[^@]", "$1*");
    }

    @Override
    public Result<Void> compensate(AtmExecutionContext context, Void outcome, FailureDetail failure) {
        // No compensation needed for sending email
        return Result.success(null);
    }
}
