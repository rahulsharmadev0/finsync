package com.finsync.bankingsystem.gateway.grpc;

import com.finsync.bankingsystem.gateway.domain.model.AtmSession;
import com.finsync.bankingsystem.gateway.domain.repository.AtmSessionRepository;
import com.finsync.bankingsystem.gateway.grpc.atm.*;
import com.finsync.bankingsystem.gateway.service.AtmAuthService;
import com.finsync.bankingsystem.gateway.service.AtmTransactionService;
import io.grpc.Status;
import io.grpc.stub.StreamObserver;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import net.devh.boot.grpc.server.service.GrpcService;

/**
 * gRPC Service Implementation for ATM operations.
 * NEW FLOW: Implements single-step authentication with PIN validation per transaction.
 * 
 * Flow:
 * 1. InitAuth - Validates card and creates session immediately
 * 2. Withdraw/Deposit/Transfer - Requires session_token + encrypted_pin
 * 3. GetBalance - Requires session_token + encrypted_pin  
 * 4. ChangePin - Requires session_token + encrypted pins
 * 5. EndSession - Closes the session
 * 
 * All business logic remains in the service layer - this is purely a protocol adapter.
 */
@Slf4j
@GrpcService
@RequiredArgsConstructor
public class AtmGrpcServiceImpl extends AtmServiceGrpc.AtmServiceImplBase {
    
    private final AtmAuthService authService;
    private final AtmTransactionService transactionService;
    private final AtmSessionRepository sessionRepository;
    
    // ============================================================================
    // Authentication Operations
    // ============================================================================
    
    /**
     * NEW FLOW: InitAuth now validates card AND creates session immediately.
     * Returns session_token and expiry timestamp for subsequent operations.
     */
    @Override
    public void initAuth(AuthInitRequest request, StreamObserver<AuthInitResponse> responseObserver) {
        try {
            log.info("gRPC InitAuth called: atmId={}, cardNumber=***{}",
                request.getAtmId(),
                maskCardNumber(request.getCardNumber()));
            
            // Convert gRPC request to DTO
            com.finsync.bankingsystem.gateway.dto.AuthInitDto.AuthInitRequest dtoRequest =
                com.finsync.bankingsystem.gateway.dto.AuthInitDto.AuthInitRequest.builder()
                    .atmId(request.getAtmId())
                    .cardNumber(request.getCardNumber())
                    .expiry(request.getExpiry())
                    .cvvHash(request.getCvvHash())
                    .build();
            
            // Call service logic - NEW: now creates session immediately
            com.finsync.bankingsystem.gateway.dto.AuthInitDto.AuthInitResponse dtoResponse =
                authService.initAuth(dtoRequest, null);
            
            // Convert DTO response to gRPC response with NEW fields
            AuthInitResponse response = AuthInitResponse.newBuilder()
                .setSessionToken(dtoResponse.getSessionToken())
                .setSessionExpiresAt(dtoResponse.getSessionExpiresAt())
                .setCardHolderName(dtoResponse.getCardHolderName())
                .setAccountType(mapAccountType(dtoResponse.getAccountType()))
                .setAccountNumber(dtoResponse.getAccountNumber())
                .setCardType(mapCardType(dtoResponse.getCardType()))
                .setCardStatus(mapCardStatus(dtoResponse.getCardStatus()))
                .setMaskedCardNumber(dtoResponse.getMaskedCardNumber())
                .setExpiryDate(dtoResponse.getExpiryDate())
                .setStatus(mapTransactionStatus(dtoResponse.getStatus()))
                .build();
            
            log.info("InitAuth successful: sessionToken={}, expiresAt={}", 
                dtoResponse.getSessionToken(), dtoResponse.getSessionExpiresAt());
            
            responseObserver.onNext(response);
            responseObserver.onCompleted();
            
        } catch (Exception e) {
            log.error("InitAuth failed: atmId={}, error={}", request.getAtmId(), e.getMessage());
            responseObserver.onError(mapExceptionToGrpcStatus(e).asRuntimeException());
        }
    }
    
    /**
     * EndSession - Closes the ATM session.
     * NEW FLOW: No longer requires atmId parameter.
     */
    @Override
    public void endSession(EndSessionRequest request, StreamObserver<EndSessionResponse> responseObserver) {
        try {
            log.info("gRPC EndSession called: sessionToken={}", request.getSessionToken());
            
            // Call service logic - NEW: no atmId required
            authService.endSession(request.getSessionToken());
            
            EndSessionResponse response = EndSessionResponse.newBuilder()
                .setStatus(TransactionStatus.APPROVED)
                .setMessage("Session ended successfully")
                .build();
            
            responseObserver.onNext(response);
            responseObserver.onCompleted();
            
        } catch (Exception e) {
            log.error("EndSession failed: sessionToken={}, error={}", 
                request.getSessionToken(), e.getMessage());
            responseObserver.onError(Status.INTERNAL
                .withDescription(e.getMessage())
                .withCause(e)
                .asRuntimeException());
        }
    }
    
    // ============================================================================
    // Transaction Operations
    // ============================================================================
    
    /**
     * Withdraw - Process cash withdrawal.
     * NEW FLOW: Requires encrypted_pin on every transaction.
     */
    @Override
    public void withdraw(WithdrawRequest request, StreamObserver<WithdrawResponse> responseObserver) {
        try {
            log.info("gRPC Withdraw called: sessionToken={}, amount={}",
                request.getSessionToken(), request.getAmount().getValue());
            
            // Extract atmId from session
            String atmId = getAtmIdFromSession(request.getSessionToken());
            
            // Convert gRPC request to DTO
            com.finsync.bankingsystem.gateway.dto.WithdrawDto.WithdrawRequest dtoRequest =
                com.finsync.bankingsystem.gateway.dto.WithdrawDto.WithdrawRequest.builder()
                    .sessionToken(request.getSessionToken())
                    .atmId(atmId)
                    .amount(java.math.BigDecimal.valueOf(request.getAmount().getValue()))
                    .encryptedPin(request.getEncryptedPin())
                    .build();
            
            // Call service logic
            com.finsync.bankingsystem.gateway.dto.WithdrawDto.WithdrawResponse dtoResponse =
                transactionService.withdraw(dtoRequest, request.getIdempotencyKey());
            
            // Convert DTO response to gRPC response
            WithdrawResponse response = WithdrawResponse.newBuilder()
                .setStatus(mapTransactionStatus(dtoResponse.getStatus()))
                .setTransactionId(dtoResponse.getTransactionId())
                .setTimestamp(System.currentTimeMillis())
                .setBalance(Amount.newBuilder()
                    .setValue(dtoResponse.getBalanceAfter().doubleValue())
                    .setCurrency("INR")
                    .build())
                .setAccountNumber("") // Retrieved from session internally
                .setWithdrawnAmount(Amount.newBuilder()
                    .setValue(dtoResponse.getAmount().doubleValue())
                    .setCurrency("INR")
                    .build())
                .build();
            
            log.info("Withdraw successful: txnId={}, amount={}", 
                dtoResponse.getTransactionId(), dtoResponse.getAmount());
            
            responseObserver.onNext(response);
            responseObserver.onCompleted();
            
        } catch (Exception e) {
            log.error("Withdraw failed: sessionToken={}, error={}", 
                request.getSessionToken(), e.getMessage());
            responseObserver.onError(mapExceptionToGrpcStatus(e).asRuntimeException());
        }
    }
    
    /**
     * Deposit - Process cash deposit.
     * NEW FLOW: Requires encrypted_pin on every transaction.
     */
    @Override
    public void deposit(DepositRequest request, StreamObserver<DepositResponse> responseObserver) {
        try {
            log.info("gRPC Deposit called: sessionToken={}, amount={}",
                request.getSessionToken(), request.getAmount().getValue());
            
            String atmId = getAtmIdFromSession(request.getSessionToken());
            
            // Convert gRPC request to DTO
            com.finsync.bankingsystem.gateway.dto.DepositDto.DepositRequest dtoRequest =
                com.finsync.bankingsystem.gateway.dto.DepositDto.DepositRequest.builder()
                    .sessionToken(request.getSessionToken())
                    .atmId(atmId)
                    .amount(java.math.BigDecimal.valueOf(request.getAmount().getValue()))
                    .encryptedPin(request.getEncryptedPin())
                    .build();
            
            // Call service logic
            com.finsync.bankingsystem.gateway.dto.DepositDto.DepositResponse dtoResponse =
                transactionService.deposit(dtoRequest, request.getIdempotencyKey());
            
            // Convert DTO response to gRPC response
            DepositResponse response = DepositResponse.newBuilder()
                .setStatus(mapTransactionStatus(dtoResponse.getStatus()))
                .setTransactionId(dtoResponse.getTransactionId())
                .setTimestamp(System.currentTimeMillis())
                .setBalance(Amount.newBuilder()
                    .setValue(dtoResponse.getBalanceAfter().doubleValue())
                    .setCurrency("INR")
                    .build())
                .setAccountNumber("") // Retrieved from session internally
                .setDepositAmount(Amount.newBuilder()
                    .setValue(dtoResponse.getAmount().doubleValue())
                    .setCurrency("INR")
                    .build())
                .build();
            
            log.info("Deposit successful: txnId={}, amount={}", 
                dtoResponse.getTransactionId(), dtoResponse.getAmount());
            
            responseObserver.onNext(response);
            responseObserver.onCompleted();
            
        } catch (Exception e) {
            log.error("Deposit failed: sessionToken={}, error={}", 
                request.getSessionToken(), e.getMessage());
            responseObserver.onError(mapExceptionToGrpcStatus(e).asRuntimeException());
        }
    }
    
    /**
     * Transfer - Process fund transfer.
     * NEW FLOW: Requires encrypted_pin on every transaction.
     */
    @Override
    public void transfer(TransferRequest request, StreamObserver<TransferResponse> responseObserver) {
        try {
            log.info("gRPC Transfer called: sessionToken={}, recipient={}, amount={}",
                request.getSessionToken(), request.getRecipientAccountNumber(),
                request.getAmount().getValue());
            
            String atmId = getAtmIdFromSession(request.getSessionToken());
            
            // Convert gRPC request to DTO
            com.finsync.bankingsystem.gateway.dto.TransferDto.TransferRequest dtoRequest =
                com.finsync.bankingsystem.gateway.dto.TransferDto.TransferRequest.builder()
                    .sessionToken(request.getSessionToken())
                    .atmId(atmId)
                    .recipientAccountNumber(request.getRecipientAccountNumber())
                    .recipientBankIfsc(request.getRecipientIfsc())
                    .amount(java.math.BigDecimal.valueOf(request.getAmount().getValue()))
                    .currency("INR")
                    .encryptedPin(request.getEncryptedPin())
                    .build();
            
            // Call service logic
            com.finsync.bankingsystem.gateway.dto.TransferDto.TransferResponse dtoResponse =
                transactionService.transfer(dtoRequest, request.getIdempotencyKey());
            
            // Convert DTO response to gRPC response
            TransferResponse response = TransferResponse.newBuilder()
                .setStatus(mapTransactionStatus(dtoResponse.getStatus().name()))
                .setTransactionId(dtoResponse.getTransactionId())
                .setTimestamp(System.currentTimeMillis())
                .setBalance(Amount.newBuilder()
                    .setValue(dtoResponse.getBalanceAfter() != null ? 
                        dtoResponse.getBalanceAfter().doubleValue() : 0.0)
                    .setCurrency("INR")
                    .build())
                .setSenderAccount("") // Retrieved from session internally
                .setRecipientAccount(dtoResponse.getRecipientAccountNumber())
                .setTransferredAmount(Amount.newBuilder()
                    .setValue(dtoResponse.getAmount().doubleValue())
                    .setCurrency("INR")
                    .build())
                .build();
            
            log.info("Transfer successful: txnId={}, amount={}", 
                dtoResponse.getTransactionId(), dtoResponse.getAmount());
            
            responseObserver.onNext(response);
            responseObserver.onCompleted();
            
        } catch (Exception e) {
            log.error("Transfer failed: sessionToken={}, error={}", 
                request.getSessionToken(), e.getMessage());
            responseObserver.onError(mapExceptionToGrpcStatus(e).asRuntimeException());
        }
    }
    
    /**
     * GetBalance - Retrieve account balance.
     * NEW FLOW: Now requires encrypted_pin for security.
     */
    @Override
    public void getBalance(BalanceRequest request, StreamObserver<BalanceResponse> responseObserver) {
        try {
            log.info("gRPC GetBalance called: sessionToken={}", request.getSessionToken());
            
            String atmId = getAtmIdFromSession(request.getSessionToken());
            
            // Call service logic - NEW: requires encrypted_pin
            com.finsync.bankingsystem.gateway.dto.BalanceResponse dtoResponse =
                transactionService.getBalance(
                    request.getSessionToken(), 
                    atmId,
                    request.getEncryptedPin()
                );
            
            // Convert DTO response to gRPC response
            BalanceResponse response = BalanceResponse.newBuilder()
                .setAvailableBalance(Amount.newBuilder()
                    .setValue(dtoResponse.getAvailableBalance().doubleValue())
                    .setCurrency(dtoResponse.getCurrency())
                    .build())
                .setTotalBalance(Amount.newBuilder()
                    .setValue(dtoResponse.getBalance().doubleValue())
                    .setCurrency(dtoResponse.getCurrency())
                    .build())
                .setHoldAmount(Amount.newBuilder()
                    .setValue(dtoResponse.getHoldAmount().doubleValue())
                    .setCurrency(dtoResponse.getCurrency())
                    .build())
                .setAccountType(mapAccountType(dtoResponse.getAccountType()))
                .setAccountNumber(dtoResponse.getAccountNumber())
                .build();
            
            log.info("GetBalance successful: accountNumber={}, balance={}", 
                dtoResponse.getAccountNumber(), dtoResponse.getBalance());
            
            responseObserver.onNext(response);
            responseObserver.onCompleted();
            
        } catch (Exception e) {
            log.error("GetBalance failed: sessionToken={}, error={}", 
                request.getSessionToken(), e.getMessage());
            
            if (e.getMessage() != null && e.getMessage().contains("SESSION_EXPIRED")) {
                responseObserver.onError(Status.UNAUTHENTICATED
                    .withDescription(e.getMessage())
                    .asRuntimeException());
            } else {
                responseObserver.onError(mapExceptionToGrpcStatus(e).asRuntimeException());
            }
        }
    }
    
    /**
     * ChangePin - Change ATM PIN.
     * NEW FLOW: Uses encrypted_old_pin and encrypted_new_pin.
     */
    @Override
    public void changePin(PinChangeRequest request, StreamObserver<PinChangeResponse> responseObserver) {
        try {
            log.info("gRPC ChangePin called: sessionToken={}", request.getSessionToken());
            
            String atmId = getAtmIdFromSession(request.getSessionToken());
            
            // Convert gRPC request to DTO
            com.finsync.bankingsystem.gateway.dto.PinChangeDto.PinChangeRequest dtoRequest =
                com.finsync.bankingsystem.gateway.dto.PinChangeDto.PinChangeRequest.builder()
                    .sessionToken(request.getSessionToken())
                    .atmId(atmId)
                    .encryptedOldPin(request.getEncryptedOldPin())
                    .encryptedNewPin(request.getEncryptedNewPin())
                    .build();
            
            // Call service logic
            com.finsync.bankingsystem.gateway.dto.PinChangeDto.PinChangeResponse dtoResponse =
                transactionService.changePIN(dtoRequest);
            
            // Convert DTO response to gRPC response
            PinChangeResponse response = PinChangeResponse.newBuilder()
                .setStatus(mapTransactionStatus(dtoResponse.getStatus()))
                .setMessage(dtoResponse.getMessage())
                .build();
            
            log.info("ChangePin successful");
            
            responseObserver.onNext(response);
            responseObserver.onCompleted();
            
        } catch (Exception e) {
            log.error("ChangePin failed: sessionToken={}, error={}", 
                request.getSessionToken(), e.getMessage());
            
            if (e.getMessage() != null && 
                (e.getMessage().contains("SESSION_EXPIRED") || 
                 e.getMessage().contains("INCORRECT") ||
                 e.getMessage().contains("PIN"))) {
                responseObserver.onError(Status.UNAUTHENTICATED
                    .withDescription(e.getMessage())
                    .asRuntimeException());
            } else {
                responseObserver.onError(mapExceptionToGrpcStatus(e).asRuntimeException());
            }
        }
    }
    
    // ============================================================================
    // Helper Methods
    // ============================================================================
    
    /**
     * Extract ATM ID from session.
     * NEW: atmId is no longer passed in request, retrieved from session instead.
     */
    private String getAtmIdFromSession(String sessionToken) {
        AtmSession session = sessionRepository.findBySessionId(sessionToken)
            .orElseThrow(() -> new RuntimeException("SESSION_EXPIRED"));
        return session.getAtmId();
    }
    
    /**
     * Map exception to appropriate gRPC Status with enhanced validation error handling.
     */
    private Status mapExceptionToGrpcStatus(Exception e) {
        String message = e.getMessage();
        
        if (message == null) {
            return Status.INTERNAL.withDescription("Internal server error").withCause(e);
        }
        
        // Handle validation errors from ValidatorSuite
        if (e instanceof com.rahulsharmadev.validatorsuite.core.ValidationException) {
            return Status.INVALID_ARGUMENT
                .withDescription("Validation failed: " + message)
                .withCause(e);
        }
        
        // Handle authentication/authorization errors
        if (message.contains("SESSION_EXPIRED") || message.contains("Invalid PIN") || 
            message.contains("INCORRECT") || message.contains("blocked")) {
            return Status.UNAUTHENTICATED.withDescription(message).withCause(e);
        }
        
        // Handle resource not found errors
        if (message.contains("not found") || message.contains("Not found")) {
            return Status.NOT_FOUND.withDescription(message).withCause(e);
        }
        
        // Handle business rule violations
        if (message.contains("Insufficient") || message.contains("not enabled") || 
            message.contains("not active") || message.contains("not allowed")) {
            return Status.FAILED_PRECONDITION.withDescription(message).withCause(e);
        }
        
        // Handle idempotency conflicts
        if (message.contains("REQUEST_IN_PROGRESS")) {
            return Status.ALREADY_EXISTS.withDescription(message).withCause(e);
        }
        
        // Handle invalid format/data errors
        if (message.contains("INVALID") || message.contains("Invalid") || 
            message.contains("REQUIRED") || message.contains("format")) {
            return Status.INVALID_ARGUMENT.withDescription(message).withCause(e);
        }
        
        return Status.INTERNAL.withDescription(message).withCause(e);
    }
    
    /**
     * Map account type string to proto enum.
     */
    private AccountType mapAccountType(String accountType) {
        if (accountType == null) return AccountType.ACCOUNT_TYPE_UNSPECIFIED;
        
        return switch (accountType.toUpperCase()) {
            case "SAVINGS" -> AccountType.SAVINGS;
            case "CURRENT" -> AccountType.CURRENT;
            case "SALARY" -> AccountType.SALARY;
            default -> AccountType.ACCOUNT_TYPE_UNSPECIFIED;
        };
    }
    
    /**
     * Map card type string to proto enum.
     */
    private CardType mapCardType(String cardType) {
        if (cardType == null) return CardType.CARD_TYPE_UNSPECIFIED;
        
        return switch (cardType.toUpperCase()) {
            case "CREDIT" -> CardType.CREDIT;
            case "DEBIT" -> CardType.DEBIT;
            default -> CardType.CARD_TYPE_UNSPECIFIED;
        };
    }
    
    /**
     * Map card status string to proto enum.
     */
    private CardStatus mapCardStatus(String cardStatus) {
        if (cardStatus == null) return CardStatus.CARD_STATUS_UNSPECIFIED;
        
        return switch (cardStatus.toUpperCase()) {
            case "ACTIVE" -> CardStatus.ACTIVE;
            case "SUSPENDED" -> CardStatus.SUSPENDED;
            case "CLOSED" -> CardStatus.CLOSED;
            case "EXPIRED" -> CardStatus.EXPIRED;
            case "BLOCKED" -> CardStatus.BLOCKED;
            case "PENDING_ACTIVATION" -> CardStatus.PENDING_ACTIVATION;
            default -> CardStatus.CARD_STATUS_UNSPECIFIED;
        };
    }
    
    /**
     * Map transaction status string to proto enum.
     */
    private TransactionStatus mapTransactionStatus(String status) {
        if (status == null) return TransactionStatus.TRANSACTION_STATUS_UNSPECIFIED;
        
        return switch (status.toUpperCase()) {
            case "PENDING" -> TransactionStatus.PENDING;
            case "APPROVED", "SUCCESS", "COMPLETED" -> TransactionStatus.APPROVED;
            case "DECLINED" -> TransactionStatus.DECLINED;
            case "FAILED" -> TransactionStatus.FAILED;
            case "REVERSED" -> TransactionStatus.REVERSED;
            case "FLAGGED" -> TransactionStatus.FLAGGED;
            default -> TransactionStatus.TRANSACTION_STATUS_UNSPECIFIED;
        };
    }
    
    /**
     * Mask card number for logging.
     */
    private String maskCardNumber(String cardNumber) {
        if (cardNumber == null || cardNumber.length() < 4) {
            return "****";
        }
        return "****" + cardNumber.substring(cardNumber.length() - 4);
    }
}
