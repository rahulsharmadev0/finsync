package com.finsync.bankingsystem.gateway.atm.service;

import com.finsync.bankingsystem.gateway.domain.entity.*;
import com.finsync.bankingsystem.gateway.domain.repository.*;
import com.finsync.bankingsystem.gateway.atm.exception.AtmException;
import com.finsync.bankingsystem.gateway.feature.card.CardNetworkClient;
import com.finsync.bankingsystem.gateway.atm.execution.Result;
import com.finsync.bankingsystem.gateway.atm.execution.TransactionContext;
import com.finsync.bankingsystem.gateway.atm.execution.TransactionExecutor;

import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import com.finsync.bankingsystem.gateway.core.util.Loggable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.validation.annotation.Validated;

import java.math.BigDecimal;
import java.util.UUID;

//! TODO: 
//!  - Refactor code: Integrate with HsmModule and use its methods for PIN validation 
//!  - Better and seprate exception handling mechanism
//!  - logs distract code readability

/**
 * ATM Transaction Service:
 * Responsible for handling all ATM-initiated transactions such as withdrawals,
 * deposits, and fund transfers that originate from our ATM network and deligate
 * requests
 * to the Card Network when necessary.
 * 
 * Not in Scope:
 * - Does not handle inbound requests coming from the Card Network.
 */

@Slf4j
@Service
@Validated
@RequiredArgsConstructor
public class AtmTransactionService {
        private final AtmAuthService atmAuthService;
        private final CardRepository cardRepository;

        private final TransactionExecutor<Void, Void> internalWithdrawalExecutor;
        private final TransactionExecutor<Void, Void> externalWithdrawalExecutor;
        private final TransactionExecutor<Void, Void> internalDepositExecutor;
        private final TransactionExecutor<Void, Void> externalDepositExecutor;
        private final TransactionExecutor<Void, Void> internalTransferExecutor;
        private final TransactionExecutor<Void, Void> externalTransferExecutor;
        private final TransactionExecutor<Void, Void> internalPinChangeExecutor;
        private final TransactionExecutor<Void, Void> externalPinChangeExecutor;
        private final TransactionExecutor<Void, Void> internalBalanceExecutor;
        private final TransactionExecutor<Void, Void> externalBalanceExecutor;
        private final TransactionExecutor<Void, Void> internalMiniStatementExecutor;
        private final TransactionExecutor<Void, Void> externalMiniStatementExecutor;

        /**
         * Process cash withdrawal with idempotency.
         * NEW FLOW: Validates PIN on every transaction.
         */
        @Transactional
        public com.finsync.bankingsystem.gateway.atm.dto.WithdrawDto.WithdrawResponseDto withdraw(
                        @Valid com.finsync.bankingsystem.gateway.atm.dto.WithdrawDto.WithdrawRequestDto request,
                        String idempotencyKey) {
                log.info("Withdraw request: sessionToken={}, atmId={}, amount={}, idempotencyKey={}",
                                request.getSessionToken(), request.getAtmId(), request.getAmount(), idempotencyKey);

                // Validate session WITH PIN (NEW: PIN validated on every transaction)
                AtmSession session = atmAuthService.validateSessionWithPin(
                                request.getSessionToken(),
                                request.getAtmId(),
                                request.getEncryptedPin());

                // Check if this is an external card
                boolean isExternal = Boolean.TRUE.equals(session.getIsExternalCard());
                String txnId = UUID.randomUUID().toString();

                TransactionContext ctx = TransactionContext.of(
                                txnId, idempotencyKey, request.getAtmId());

                // Populate Context
                ctx.putData("amount", request.getAmount());
                ctx.putData("transactionType", "WITHDRAWAL");
                ctx.putData("cardNumber", session.getCardNumber());
                ctx.putData("encryptedPin", request.getEncryptedPin());
                ctx.putData("transactionType", "WITHDRAWAL");

                Result<Void> result;

                if (isExternal) {
                        result = externalWithdrawalExecutor.execute(null, ctx);
                } else {
                        // Lookup card for internal processing to get account ID
                        com.finsync.bankingsystem.gateway.domain.entity.Card card = cardRepository
                                        .findByCardNumber(session.getCardNumber())
                                        .orElseThrow(() -> AtmException.INVALID_PIN.toException()); // Should be caught
                                                                                                    // earlier normally

                        ctx.putData("accountId", card.getAccountId());
                        result = internalWithdrawalExecutor.execute(null, ctx);
                }

                if (result.isFailure()) {
                        throw (RuntimeException) result.getError().get();
                }

                // Construct Response based on context data
                // For simplified flow, we return a standard success response
                // In a real system, we'd extract the Txn ID from the context (it might be
                // different for external)
                String finalTxnId = (String) ctx.getData("networkTxnId");
                if (finalTxnId == null) {
                        com.finsync.bankingsystem.gateway.feature.transaction.dto.TransactionResponseDto resp = (com.finsync.bankingsystem.gateway.feature.transaction.dto.TransactionResponseDto) ctx
                                        .getData("transactionResponse");
                        if (resp != null)
                                finalTxnId = resp.getTransactionId();
                        else
                                finalTxnId = txnId;
                }

                BigDecimal balanceAfter = (BigDecimal) ctx.getData("balanceAfter");
                if (balanceAfter == null) { // Try internal response
                        com.finsync.bankingsystem.gateway.feature.transaction.dto.TransactionResponseDto resp = (com.finsync.bankingsystem.gateway.feature.transaction.dto.TransactionResponseDto) ctx
                                        .getData("transactionResponse");
                        if (resp != null)
                                balanceAfter = resp.getSenderBalanceAfter();
                }

                return com.finsync.bankingsystem.gateway.atm.dto.WithdrawDto.WithdrawResponseDto.builder()
                                .transactionId(finalTxnId)
                                .status("APPROVED")
                                .amount(request.getAmount())
                                .message("Withdrawal successful")
                                .balanceAfter(balanceAfter)
                                .build();
        }

        /**
         * Executes the actual withdrawal transaction initiated from our ATM network.
         *
         * 1️⃣ Same-Bank Withdrawal (On-Us)
         * → The cardholder’s account belongs to our bank.
         * → We are the system of record.
         * → Steps:
         * 1. Validate card PIN via HSM or stored HSM-PIN hash.
         * 2. Verify sufficient available balance.
         * 3. Atomically debit the customer’s account.
         * 4. Update ATM cash balance (cash dispensed).
         * 5. Record transaction as ✅ APPROVED with full before/after snapshots.
         * → No Card Network interaction required.
         *
         * 2️⃣ Inter-Bank Withdrawal (Off-Us via Card Network)
         * → The cardholder’s account belongs to another bank.
         * → The withdrawal is initiated at one of our ATMs, but the account resides
         * elsewhere.
         * → We act only as the acquiring bank (facilitator).
         * → Steps:
         * 1. Create 🕓 PENDING audit entry for the withdrawal request.
         * 2. Send withdrawal authorization request to the Card Network (blocking call).
         * 3. Wait for Card Network response:
         * - ✅ SUCCESS → Record audit event as successful and dispense cash.
         * - ❌ FAILURE → Record audit event as failed, no cash dispensed.
         * 4. No debit/credit occurs in our ledger — issuer bank handles account debit.
         * → The Card Network routes the transaction to the card-issuing bank for
         * authorization and final settlement.
         *
         * 3️⃣ Notes:
         * → This method does NOT handle inbound withdrawal authorizations coming
         * *from* the Card Network (i.e. when we are the card-issuing bank).
         * Those are processed separately in the issuer-side handler.
         * → Here, we handle only withdrawals initiated at our ATM terminals.
         */

        /**
         * Process cash deposit with idempotency.
         */
        @Loggable
        // @Transactional // Transaction managed by Executor inner steps or service
        // calls
        public com.finsync.bankingsystem.gateway.atm.dto.DepositDto.DepositResponseDto deposit(
                        @Valid com.finsync.bankingsystem.gateway.atm.dto.DepositDto.DepositRequestDto request,
                        String idempotencyKey) {
                log.info("Deposit request: sessionToken={}, atmId={}, amount={}, idempotencyKey={}",
                                request.getSessionToken(), request.getAtmId(), request.getAmount(), idempotencyKey);

                // Validate session
                AtmSession session = atmAuthService.validateSessionWithPin(
                                request.getSessionToken(),
                                request.getAtmId(),
                                request.getEncryptedPin());

                String txnId = UUID.randomUUID().toString();
                TransactionContext ctx = TransactionContext
                                .of(txnId, idempotencyKey, request.getAtmId());

                ctx.putData("amount", request.getAmount());
                ctx.putData("cardNumber", session.getCardNumber());
                ctx.putData("encryptedPin", request.getEncryptedPin());
                ctx.putData("transactionType", "DEPOSIT");

                Result<Void> result;

                if (Boolean.TRUE.equals(session.getIsExternalCard())) {
                        result = externalDepositExecutor.execute(null, ctx);
                } else {
                        // Lookup card for internal processing to get account ID
                        com.finsync.bankingsystem.gateway.domain.entity.Card card = cardRepository
                                        .findByCardNumber(session.getCardNumber())
                                        .orElseThrow(() -> AtmException.INVALID_PIN.toException());

                        ctx.putData("accountId", card.getAccountId());
                        result = internalDepositExecutor.execute(null, ctx);
                }

                if (result.isFailure()) {
                        throw (RuntimeException) result.getError().get();
                }

                // Construct Response
                String finalTxnId = (String) ctx.getData("networkTxnId");
                if (finalTxnId == null) {
                        com.finsync.bankingsystem.gateway.feature.transaction.dto.TransactionResponseDto resp = (com.finsync.bankingsystem.gateway.feature.transaction.dto.TransactionResponseDto) ctx
                                        .getData("transactionResponse");
                        if (resp != null) {
                                finalTxnId = resp.getTransactionId();
                        } else {
                                finalTxnId = txnId;
                        }
                }

                BigDecimal balanceAfter = (BigDecimal) ctx.getData("balanceAfter");

                return com.finsync.bankingsystem.gateway.atm.dto.DepositDto.DepositResponseDto.builder()
                                .transactionId(finalTxnId)
                                .status("APPROVED")
                                .amount(request.getAmount())
                                .message("Deposit Successful")
                                .balanceAfter(balanceAfter)
                                .build();
        }

        /**
         * Process fund transfer with idempotency.
         * NEW FLOW: Validates PIN on every transaction.
         */
        /**
         * Process fund transfer with idempotency.
         */
        @Loggable
        // @Transactional // Transaction managed by Executor inner steps or service
        // calls
        public com.finsync.bankingsystem.gateway.atm.dto.TransferDto.TransferResponseDto transfer(
                        @Valid com.finsync.bankingsystem.gateway.atm.dto.TransferDto.TransferRequestDto request,
                        String idempotencyKey) {
                log.info("Transfer request: sessionToken={}, atmId={}, toAccount={}, amount={}, idempotencyKey={}",
                                request.getSessionToken(), request.getAtmId(), request.getRecipientAccountNumber(),
                                request.getAmount(), idempotencyKey);

                // Validate session
                AtmSession session = atmAuthService.validateSessionWithPin(
                                request.getSessionToken(),
                                request.getAtmId(),
                                request.getEncryptedPin());

                String txnId = UUID.randomUUID().toString();
                TransactionContext ctx = TransactionContext
                                .of(txnId, idempotencyKey, request.getAtmId());

                ctx.putData("amount", request.getAmount());
                ctx.putData("cardNumber", session.getCardNumber());
                ctx.putData("encryptedPin", request.getEncryptedPin());
                ctx.putData("transactionType", "TRANSFER");
                ctx.putData("recipientAccountNumber", request.getRecipientAccountNumber());
                ctx.putData("recipientIfsc", request.getRecipientIfsc());

                Result<Void> result;

                // Logic to decide Internal vs External
                // If sender is external OR receiver is external (different bank code), it's
                // external transfer.
                // For simplicity, checking if card is external OR if recipient bank is
                // different.
                // But InternalTransferStep checks if BOTH are internal.

                boolean isExternalCard = Boolean.TRUE.equals(session.getIsExternalCard());
                boolean isExternalRecipient = isExternalRecipient(request.getRecipientIfsc());

                if (isExternalCard || isExternalRecipient) {
                        result = externalTransferExecutor.execute(null, ctx);
                } else {
                        // Internal Transfer: Sender is ours, Recipient is ours.
                        // Lookup card to get account ID
                        com.finsync.bankingsystem.gateway.domain.entity.Card card = cardRepository
                                        .findByCardNumber(session.getCardNumber())
                                        .orElseThrow(() -> AtmException.INVALID_PIN.toException());

                        ctx.putData("accountId", card.getAccountId());
                        result = internalTransferExecutor.execute(null, ctx);
                }

                if (result.isFailure()) {
                        throw (RuntimeException) result.getError().get();
                }

                // Construct Response
                com.finsync.bankingsystem.gateway.feature.transaction.dto.TransactionResponseDto resp = (com.finsync.bankingsystem.gateway.feature.transaction.dto.TransactionResponseDto) ctx
                                .getData("transactionResponse");

                if (resp == null) {
                        // Should ideally not happen for success internal, maybe for external
                        // placeholder success
                        return com.finsync.bankingsystem.gateway.atm.dto.TransferDto.TransferResponseDto.builder()
                                        .transactionId(txnId)
                                        .status(Transaction.TransactionStatus.APPROVED)
                                        .amount(request.getAmount())
                                        .recipientAccountNumber(request.getRecipientAccountNumber())
                                        .message("Transfer processing initiated")
                                        .build();
                }

                return com.finsync.bankingsystem.gateway.atm.dto.TransferDto.TransferResponseDto.builder()
                                .transactionId(resp.getTransactionId())
                                .status(resp.getTransactionStatus())
                                .amount(resp.getAmount())
                                .balanceAfter(resp.getSenderBalanceAfter())
                                .recipientAccountNumber(request.getRecipientAccountNumber())
                                .message("Transfer Successful")
                                .build();
        }

        private boolean isExternalRecipient(com.finsync.bankingsystem.gateway.domain.entity.IfscCode ifsc) {
                // Assuming we have a way to check our own bank code.
                // For now, hardcoding or assuming "FIN" is us, or if logic requires it.
                // But lacking clear "Our Bank Code" config, checking logic:
                // If IFSC is null or empty, assume internal? Or simple check.
                // Let's assume generic check or placeholder.
                // Better: If InternalTransferStep fails finding account, it fails.
                // But we need to route.
                // Let's assume ifsc is provided it MIGHT be external.
                // If recipientIfsc is not null and code != "FINS001" (Example).
                // Let's keep it simple: If Card is internal, try internal transfer.
                // InternalTransferStep validates recipient exists internally.
                // If recipient doesn't exist internally, it might be external but we need
                // routing.
                // Given the placeholder nature of External, let's Route to External if Card is
                // External.
                // If Card is Internal, try Internal.
                // BUT what if Card is Internal and Recipient is External?
                // User implementation plan for ExternalTransferStep is placeholder.
                // So if we route to Internal and it fails, it fails.
                return false; // Delegating decision to caller or logic above.
        }

        /**
         * Get account balance.
         * NEW FLOW: Requires PIN validation for balance inquiry (enhanced security).
         */
        @Transactional
        public com.finsync.bankingsystem.gateway.atm.dto.BalanceResponseDto getBalance(String sessionToken,
                        String atmId, String encryptedPin) {
                log.info("Balance inquiry request: sessionToken={}, atmId={}", sessionToken, atmId);

                AtmSession session = atmAuthService.validateSessionWithPin(sessionToken, atmId, encryptedPin);

                String txnId = UUID.randomUUID().toString();
                // Potentially generate a deterministic key for idempotency if needed, but
                // unique
                // per request is safer here
                String idempotencyKey = UUID.randomUUID().toString();

                TransactionContext ctx = TransactionContext
                                .of(txnId, idempotencyKey, atmId);

                ctx.putData("cardNumber", session.getCardNumber());
                ctx.putData("encryptedPin", encryptedPin); // Required for external calls

                boolean isExternal = Boolean.TRUE.equals(session.getIsExternalCard());

                Result<Void> result;

                if (isExternal) {
                        result = externalBalanceExecutor.execute(null, ctx);
                } else {
                        result = internalBalanceExecutor.execute(null, ctx);
                }

                if (result.isFailure()) {
                        throw (RuntimeException) result.getError().get();
                }

                return (com.finsync.bankingsystem.gateway.atm.dto.BalanceResponseDto) ctx
                                .getData("balanceResponse");
        }

        // Helper methods

        /**
         * Change ATM PIN.
         */
        @Transactional
        public com.finsync.bankingsystem.gateway.atm.dto.PinChangeDto.PinChangeResponseDto changePIN(
                        @Valid com.finsync.bankingsystem.gateway.atm.dto.PinChangeDto.PinChangeRequestDto request) {
                log.info("PIN change request: sessionToken={}, atmId={}", request.getSessionToken(),
                                request.getAtmId());

                // Validate session - initial check, though detailed check handles pin
                // validation usually
                // But for PIN change we validate old pin too.
                // The validateSessionWithPin checks the 'current' pin sent in request?
                // request has 'encryptedOldPin'.
                // The auth service validates it against stored PIN.

                AtmSession session = atmAuthService.validateSessionWithPin(
                                request.getSessionToken(),
                                request.getAtmId(),
                                request.getEncryptedOldPin());

                String txnId = UUID.randomUUID().toString();
                // Idempotency key not strictly in request here?
                // Assuming no idempotency key in PinChangeRequestDto based on method signature
                // So generating random or using one if available.
                // The interface shows just Valid PinChangeRequestDto.
                String idempotencyKey = UUID.randomUUID().toString();

                TransactionContext ctx = TransactionContext.of(txnId, idempotencyKey, request.getAtmId());

                ctx.putData("cardNumber", session.getCardNumber());
                ctx.putData("encryptedOldPin", request.getEncryptedOldPin());
                ctx.putData("encryptedNewPin", request.getEncryptedNewPin());

                boolean isExternal = Boolean.TRUE.equals(session.getIsExternalCard());

                Result<Void> result;

                if (isExternal) {
                        result = externalPinChangeExecutor.execute(null, ctx);
                } else {
                        result = internalPinChangeExecutor.execute(null, ctx);
                }

                if (result.isFailure()) {
                        throw (RuntimeException) result.getError().get();
                }

                com.finsync.bankingsystem.gateway.atm.dto.PinChangeDto.PinChangeResponseDto response = (com.finsync.bankingsystem.gateway.atm.dto.PinChangeDto.PinChangeResponseDto) ctx
                                .getData("pinChangeResponse");

                if (response == null) {
                        // Fallback
                        return new com.finsync.bankingsystem.gateway.atm.dto.PinChangeDto.PinChangeResponseDto(
                                        "SUCCESS", "PIN Change Processed");
                }

                return response;
        }

        /**
         * Get Mini Statement.
         */
        @Transactional
        @Loggable
        public com.finsync.bankingsystem.gateway.atm.dto.MiniStatementDto.ResponseDto getMiniStatement(
                        @Valid com.finsync.bankingsystem.gateway.atm.dto.MiniStatementDto.RequestDto request) {

                // Validate session
                AtmSession session = atmAuthService.validateSessionWithPin(
                                request.getSessionToken(),
                                request.getAtmId(),
                                request.getEncryptedPin());

                String txnId = UUID.randomUUID().toString();
                String idempotencyKey = UUID.randomUUID().toString();

                TransactionContext ctx = TransactionContext.of(txnId, idempotencyKey, request.getAtmId());

                ctx.putData("cardNumber", session.getCardNumber());
                ctx.putData("encryptedPin", request.getEncryptedPin());
                ctx.putData("daysAgo", request.getDaysAgo());

                // For internal processing we might need accountId
                if (Boolean.FALSE.equals(session.getIsExternalCard())) {
                        com.finsync.bankingsystem.gateway.domain.entity.Card card = cardRepository
                                        .findByCardNumber(session.getCardNumber())
                                        .orElseThrow(() -> AtmException.INVALID_PIN.toException());
                        ctx.putData("accountId", card.getAccountId());
                }

                boolean isExternal = Boolean.TRUE.equals(session.getIsExternalCard());
                Result<Void> result;

                if (isExternal) {
                        result = externalMiniStatementExecutor.execute(null, ctx);
                } else {
                        result = internalMiniStatementExecutor.execute(null, ctx);
                }

                if (result.isFailure()) {
                        throw (RuntimeException) result.getError().get();
                }

                return (com.finsync.bankingsystem.gateway.atm.dto.MiniStatementDto.ResponseDto) ctx
                                .getData("miniStatementResponse");
        }
}
