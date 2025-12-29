package com.finsync.bankingsystem.gateway.atm.service;

import com.finsync.bankingsystem.gateway.domain.entity.*;
import com.finsync.bankingsystem.gateway.atm.execution.AtmExecutionContext;
import com.finsync.bankingsystem.gateway.atm.execution.steps.SessionValidationStep;
import com.finsync.bankingsystem.gateway.core.executor.Result;
import com.finsync.bankingsystem.gateway.core.executor.StepExecutor;

import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import com.finsync.bankingsystem.gateway.core.util.Loggable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.validation.annotation.Validated;

import java.util.UUID;

/**
 * ATM Transaction Service:
 * Responsible for handling all ATM-initiated transactions such as withdrawals,
 * deposits, and fund transfers that originate from our ATM network and delegate
 * requests to the Card Network when necessary.
 * 
 * <p>
 * <b>Refactored:</b> Service layer now delegates session validation, card
 * lookup,
 * and route determination to {@code SessionValidationStep} (GAP-002 fix).
 * Context is populated with typed fields for compile-time safety.
 * </p>
 * 
 * Not in Scope:
 * - Does not handle inbound requests coming from the Card Network.
 */
@Slf4j
@Service
@Validated
@RequiredArgsConstructor
public class AtmTransactionService {

        // Session validation step - used to determine route before executor selection
        private final SessionValidationStep sessionValidationStep;

        // Withdrawal executors
        private final StepExecutor<Void, Void, AtmExecutionContext> internalWithdrawalExecutor;
        private final StepExecutor<Void, Void, AtmExecutionContext> externalWithdrawalExecutor;

        // Deposit executors
        private final StepExecutor<Void, Void, AtmExecutionContext> internalDepositExecutor;
        private final StepExecutor<Void, Void, AtmExecutionContext> externalDepositExecutor;

        // Transfer executors
        private final StepExecutor<Void, Void, AtmExecutionContext> internalTransferExecutor;
        private final StepExecutor<Void, Void, AtmExecutionContext> externalTransferExecutor;

        // PIN change executors
        private final StepExecutor<Void, Void, AtmExecutionContext> internalPinChangeExecutor;
        private final StepExecutor<Void, Void, AtmExecutionContext> externalPinChangeExecutor;

        // Balance inquiry executors
        private final StepExecutor<Void, Void, AtmExecutionContext> internalBalanceExecutor;
        private final StepExecutor<Void, Void, AtmExecutionContext> externalBalanceExecutor;

        // Mini statement executors
        private final StepExecutor<Void, Void, AtmExecutionContext> internalMiniStatementExecutor;
        private final StepExecutor<Void, Void, AtmExecutionContext> externalMiniStatementExecutor;

        // ==================== WITHDRAWAL ====================

        /**
         * Process cash withdrawal with idempotency.
         * Session validation, card lookup, and route determination are handled by
         * SessionValidationStep.
         */
        @Transactional
        public com.finsync.bankingsystem.gateway.atm.dto.WithdrawDto.WithdrawResponseDto withdraw(
                        @Valid com.finsync.bankingsystem.gateway.atm.dto.WithdrawDto.WithdrawRequestDto request,
                        String idempotencyKey) {
                log.info("Withdraw request: atmId={}, amount={}, idempotencyKey={}",
                                request.getAtmId(), request.getAmount(), idempotencyKey);

                AtmExecutionContext ctx = createContext(request.getAtmId(), idempotencyKey);
                ctx.setSessionToken(request.getSessionToken());
                ctx.setEncryptedPin(request.getEncryptedPin());
                ctx.setAmount(request.getAmount());
                ctx.setTransactionType("WITHDRAWAL");

                // Execute - first validate session, then route to correct executor
                executeWithRouting(ctx, internalWithdrawalExecutor, externalWithdrawalExecutor);

                // Build response using typed context accessors
                return com.finsync.bankingsystem.gateway.atm.dto.WithdrawDto.WithdrawResponseDto.builder()
                                .transactionId(ctx.resolveTransactionId())
                                .status("APPROVED")
                                .amount(request.getAmount())
                                .message("Withdrawal successful")
                                .balanceAfter(ctx.resolveBalanceAfter())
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

        // ==================== DEPOSIT ====================

        /**
         * Process cash deposit with idempotency.
         * Session validation, card lookup, and route determination are handled by
         * SessionValidationStep.
         */
        @Loggable
        public com.finsync.bankingsystem.gateway.atm.dto.DepositDto.DepositResponseDto deposit(
                        @Valid com.finsync.bankingsystem.gateway.atm.dto.DepositDto.DepositRequestDto request,
                        String idempotencyKey) {
                log.info("Deposit request: atmId={}, amount={}, idempotencyKey={}",
                                request.getAtmId(), request.getAmount(), idempotencyKey);

                // Create context with typed fields (GAP-002 fix)
                AtmExecutionContext ctx = createContext(request.getAtmId(), idempotencyKey);
                ctx.setSessionToken(request.getSessionToken());
                ctx.setEncryptedPin(request.getEncryptedPin());
                ctx.setAmount(request.getAmount());
                ctx.setTransactionType("DEPOSIT");

                // Execute - SessionValidationStep handles session/card/route determination
                executeWithRouting(ctx, internalDepositExecutor, externalDepositExecutor);

                // Build response using typed context accessors
                return com.finsync.bankingsystem.gateway.atm.dto.DepositDto.DepositResponseDto.builder()
                                .transactionId(ctx.resolveTransactionId())
                                .status("APPROVED")
                                .amount(request.getAmount())
                                .message("Deposit Successful")
                                .balanceAfter(ctx.resolveBalanceAfter())
                                .build();
        }

        // ==================== TRANSFER ====================

        /**
         * Process fund transfer with idempotency.
         * Session validation, card lookup, and route determination are handled by
         * SessionValidationStep.
         * 
         * <p>
         * Transfer routing is special: external if sender is external OR recipient bank
         * is different.
         * </p>
         */
        @Loggable
        public com.finsync.bankingsystem.gateway.atm.dto.TransferDto.TransferResponseDto transfer(
                        @Valid com.finsync.bankingsystem.gateway.atm.dto.TransferDto.TransferRequestDto request,
                        String idempotencyKey) {
                log.info("Transfer request: atmId={}, toAccount={}, amount={}, idempotencyKey={}",
                                request.getAtmId(), request.getRecipientAccountNumber(),
                                request.getAmount(), idempotencyKey);

                // Create context with typed fields (GAP-002 fix)
                AtmExecutionContext ctx = createContext(request.getAtmId(), idempotencyKey);
                ctx.setSessionToken(request.getSessionToken());
                ctx.setEncryptedPin(request.getEncryptedPin());
                ctx.setAmount(request.getAmount());
                ctx.setTransactionType("TRANSFER");
                ctx.setRecipientAccountNumber(request.getRecipientAccountNumber());
                ctx.setRecipientIfsc(request.getRecipientIfsc());

                // Execute with special transfer routing (checks both card and recipient)
                executeTransferWithRouting(ctx, request.getRecipientIfsc());

                // Build response using typed context accessors
                return com.finsync.bankingsystem.gateway.atm.dto.TransferDto.TransferResponseDto.builder()
                                .transactionId(ctx.resolveTransactionId())
                                .status(ctx.getTransactionResponse() != null
                                                ? ctx.getTransactionResponse().getTransactionStatus()
                                                : Transaction.TransactionStatus.APPROVED)
                                .amount(request.getAmount())
                                .balanceAfter(ctx.resolveBalanceAfter())
                                .recipientAccountNumber(request.getRecipientAccountNumber())
                                .message("Transfer Successful")
                                .build();
        }

        private boolean isExternalRecipient(com.finsync.bankingsystem.gateway.domain.entity.IfscCode ifsc) {
                if (ifsc == null || ifsc.getCode() == null) {
                        return false;
                }
                // Check if the IFSC code belongs to our bank (HDFC)
                return !ifsc.getCode().toUpperCase().startsWith("HDFC");
        }

        // ==================== BALANCE INQUIRY ====================

        /**
         * Get account balance.
         * Session validation and route determination are handled by
         * SessionValidationStep.
         */
        @Transactional
        public com.finsync.bankingsystem.gateway.atm.dto.BalanceResponseDto getBalance(
                        String sessionToken, String atmId, String encryptedPin) {
                log.info("Balance inquiry request: atmId={}", atmId);

                // Create context with typed fields (GAP-002 fix)
                AtmExecutionContext ctx = createContext(atmId, UUID.randomUUID().toString());
                ctx.setSessionToken(sessionToken);
                ctx.setEncryptedPin(encryptedPin);

                // Execute - SessionValidationStep handles session/card/route determination
                executeWithRouting(ctx, internalBalanceExecutor, externalBalanceExecutor);

                return ctx.getBalanceResponse();
        }

        // ==================== PIN CHANGE ====================

        /**
         * Change ATM PIN.
         * Session validation and route determination are handled by
         * SessionValidationStep.
         * 
         * <p>
         * Note: For PIN change, we validate the OLD PIN via SessionValidationStep.
         * </p>
         */
        @Transactional
        public com.finsync.bankingsystem.gateway.atm.dto.PinChangeDto.PinChangeResponseDto changePIN(
                        @Valid com.finsync.bankingsystem.gateway.atm.dto.PinChangeDto.PinChangeRequestDto request) {
                log.info("PIN change request: atmId={}", request.getAtmId());

                // Create context with typed fields (GAP-002 fix)
                AtmExecutionContext ctx = createContext(request.getAtmId(), UUID.randomUUID().toString());
                ctx.setSessionToken(request.getSessionToken());
                ctx.setEncryptedPin(request.getEncryptedOldPin()); // Old PIN for validation

                // Store new PIN in context for the PIN change step to use
                ctx.store("encryptedNewPin", request.getEncryptedNewPin());

                // Execute - SessionValidationStep handles session/card/route determination
                executeWithRouting(ctx, internalPinChangeExecutor, externalPinChangeExecutor);

                // Get response from typed field or use fallback
                com.finsync.bankingsystem.gateway.atm.dto.PinChangeDto.PinChangeResponseDto response = ctx
                                .get("pinChangeResponse");
                if (response == null) {
                        return new com.finsync.bankingsystem.gateway.atm.dto.PinChangeDto.PinChangeResponseDto(
                                        "SUCCESS", "PIN Change Processed");
                }
                return response;
        }

        // ==================== MINI STATEMENT ====================

        /**
         * Get Mini Statement.
         * Session validation, card lookup, and route determination are handled by
         * SessionValidationStep.
         */
        @Transactional
        @Loggable
        public com.finsync.bankingsystem.gateway.atm.dto.MiniStatementDto.ResponseDto getMiniStatement(
                        @Valid com.finsync.bankingsystem.gateway.atm.dto.MiniStatementDto.RequestDto request) {
                log.info("Mini statement request: atmId={}", request.getAtmId());

                // Create context with typed fields (GAP-002 fix)
                AtmExecutionContext ctx = createContext(request.getAtmId(), UUID.randomUUID().toString());
                ctx.setSessionToken(request.getSessionToken());
                ctx.setEncryptedPin(request.getEncryptedPin());
                ctx.setDaysAgo(request.getDaysAgo());

                // Execute - SessionValidationStep handles session/card/route determination
                executeWithRouting(ctx, internalMiniStatementExecutor, externalMiniStatementExecutor);

                return ctx.get("miniStatementResponse");
        }

        // ==================== HELPER METHODS ====================

        /**
         * Creates a new AtmExecutionContext with generated transaction ID.
         */
        private AtmExecutionContext createContext(String atmId, String idempotencyKey) {
                String txnId = UUID.randomUUID().toString();
                return new AtmExecutionContext(txnId, idempotencyKey, atmId);
        }

        private void executeWithRouting(
                        AtmExecutionContext ctx,
                        StepExecutor<Void, Void, AtmExecutionContext> internalExecutor,
                        StepExecutor<Void, Void, AtmExecutionContext> externalExecutor) {

                // Route to appropriate executor based on determined route
                Result<Void> result;
                if (ctx.isExternal()) {
                        log.debug("Routing to external executor for ATM: {}", ctx.getAtmId());
                        result = externalExecutor.execute(null, ctx);
                } else {
                        log.debug("Routing to internal executor for ATM: {}", ctx.getAtmId());
                        result = internalExecutor.execute(null, ctx);
                }

                if (result.isFailure()) {
                        throw (RuntimeException) result.getError().get();
                }
        }

        /**
         * Special routing for transfers - considers both card type AND recipient bank.
         * 
         * <p>
         * Transfer is external if:
         * </p>
         * <ul>
         * <li>Card is from external bank (Off-Us), OR</li>
         * <li>Recipient bank is different from ours</li>
         * </ul>
         */
        private void executeTransferWithRouting(
                        AtmExecutionContext ctx,
                        com.finsync.bankingsystem.gateway.domain.entity.IfscCode recipientIfsc) {

                // Step 1: Validate session and determine route
                Result<AtmSession> sessionResult = sessionValidationStep.execute(ctx);
                if (sessionResult.isFailure()) {
                        throw (RuntimeException) sessionResult.getError().get();
                }

                // Step 2: Determine routing - external if card OR recipient is external
                // Use session from context (set by SessionValidationStep) instead of separate
                // field
                boolean externalRecipient = isExternalRecipient(recipientIfsc);
                boolean isExternalCard = ctx.getSession() != null && ctx.getSession().getIsExternalCard();
                boolean useExternalExecutor = isExternalCard || externalRecipient;

                Result<Void> result;
                if (useExternalExecutor) {
                        log.debug("Routing transfer to external executor (externalCard={}, externalRecipient={})",
                                        isExternalCard, externalRecipient);
                        result = externalTransferExecutor.execute(null, ctx);
                } else {
                        log.debug("Routing transfer to internal executor");
                        result = internalTransferExecutor.execute(null, ctx);
                }

                if (result.isFailure()) {
                        throw (RuntimeException) result.getError().get();
                }
        }
}
