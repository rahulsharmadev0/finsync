package com.finsync.bankingsystem.gateway.grpc;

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
 * This service wraps existing HTTP REST business logic to provide gRPC endpoints.
 * All business logic remains in the service layer - this is purely a protocol adapter.
 */
@Slf4j
@GrpcService
@RequiredArgsConstructor
public class AtmGrpcServiceImpl extends AtmServiceGrpc.AtmServiceImplBase {
    
    private final AtmAuthService authService;
    private final AtmTransactionService transactionService;
    
    // ============================================================================
    // Authentication Operations
    // ============================================================================
    
    @Override
    public void initAuth(AuthInitRequest request, StreamObserver<AuthInitResponse> responseObserver) {
        try {
            log.info("gRPC InitAuth called: atmId={}, cardNumber=***{}",
                request.getAtmId(),
                request.getCardNumber().substring(Math.max(0, request.getCardNumber().length() - 4)));
            
            // Convert gRPC request to DTO
            com.finsync.bankingsystem.gateway.dto.AuthInitDto.AuthInitRequest dtoRequest =
                com.finsync.bankingsystem.gateway.dto.AuthInitDto.AuthInitRequest.builder()
                    .atmId(request.getAtmId())
                    .cardNumber(request.getCardNumber())
                    .expiry(request.getExpiry())
                    .cvv(request.getCvv())
                    .build();
            
            // Call existing service logic
            com.finsync.bankingsystem.gateway.dto.AuthInitDto.AuthInitResponse dtoResponse =
                authService.initAuth(dtoRequest, null);
            
            // Convert DTO response to gRPC response
            AuthInitResponse response = AuthInitResponse.newBuilder()
                .setCardHolderName(dtoResponse.getCardHolderName())
                .setAccountType(dtoResponse.getAccountType())
                .setAccountNumber(dtoResponse.getAccountNumber())
                .setCardNumber(dtoResponse.getCardNumber())
                .setExpiryDate(dtoResponse.getExpiryDate())
                .setCardStatus(dtoResponse.getCardStatus())
                .setCardType(dtoResponse.getCardType())
                .setStatus(dtoResponse.getStatus())
                .build();
            
            responseObserver.onNext(response);
            responseObserver.onCompleted();
            
        } catch (Exception e) {
            log.error("InitAuth failed", e);
            responseObserver.onError(Status.INTERNAL
                .withDescription(e.getMessage())
                .withCause(e)
                .asRuntimeException());
        }
    }
    
    @Override
    public void verifyPin(PinVerificationRequest request, StreamObserver<PinVerificationResponse> responseObserver) {
        try {
            log.info("gRPC VerifyPin called: atmId={}, cardNumber=***{}",
                request.getAtmId(),
                request.getCardNumber().substring(Math.max(0, request.getCardNumber().length() - 4)));
            
            // Convert gRPC request to DTO
            com.finsync.bankingsystem.gateway.dto.PinVerificationDto.PinVerificationRequest dtoRequest =
                com.finsync.bankingsystem.gateway.dto.PinVerificationDto.PinVerificationRequest.builder()
                    .atmId(request.getAtmId())
                    .cardNumber(request.getCardNumber())
                    .pin(request.getPin())
                    .build();
            
            // Call existing service logic (using dummy TLS session info)
            com.finsync.bankingsystem.gateway.dto.PinVerificationDto.PinVerificationResponse dtoResponse =
                authService.verifyPin(dtoRequest, "grpc-session-" + System.currentTimeMillis(), "grpc-cert");
            
            // Convert DTO response to gRPC response
            // Calculate expires at timestamp from expiresIn seconds
            long expiresAt = System.currentTimeMillis() + (dtoResponse.getExpiresIn() * 1000L);
            
            PinVerificationResponse response = PinVerificationResponse.newBuilder()
                .setSessionToken(dtoResponse.getSessionId())
                .setAccountId(dtoResponse.getAccountId())
                .setCardHolderName("") // Not available in current DTO
                .setStatus("SUCCESS")
                .setExpiresAt(expiresAt)
                .build();
            
            responseObserver.onNext(response);
            responseObserver.onCompleted();
            
        } catch (Exception e) {
            log.error("VerifyPin failed", e);
            responseObserver.onError(Status.UNAUTHENTICATED
                .withDescription(e.getMessage())
                .withCause(e)
                .asRuntimeException());
        }
    }
    
    @Override
    public void endSession(SessionEndRequest request, StreamObserver<SessionEndResponse> responseObserver) {
        try {
            log.info("gRPC EndSession called: sessionToken={}, atmId={}",
                request.getSessionToken(), request.getAtmId());
            
            // Convert gRPC request to DTO
            com.finsync.bankingsystem.gateway.dto.SessionEndDto.SessionEndRequest dtoRequest =
                com.finsync.bankingsystem.gateway.dto.SessionEndDto.SessionEndRequest.builder()
                    .sessionToken(request.getSessionToken())
                    .atmId(request.getAtmId())
                    .build();
            
            // Call existing service logic
            authService.endSession(dtoRequest.getSessionToken(), dtoRequest.getAtmId());
            
            // Build response
            SessionEndResponse response = SessionEndResponse.newBuilder()
                .setStatus("SESSION_CLOSED")
                .setMessage("Session ended successfully")
                .build();
            
            responseObserver.onNext(response);
            responseObserver.onCompleted();
            
        } catch (Exception e) {
            log.error("EndSession failed", e);
            responseObserver.onError(Status.INTERNAL
                .withDescription(e.getMessage())
                .withCause(e)
                .asRuntimeException());
        }
    }
    
    // ============================================================================
    // Transaction Operations
    // ============================================================================
    
    @Override
    public void withdraw(WithdrawRequest request, StreamObserver<WithdrawResponse> responseObserver) {
        try {
            log.info("gRPC Withdraw called: sessionToken={}, atmId={}, amount={}",
                request.getSessionToken(), request.getAtmId(), request.getAmount());
            
            // Convert gRPC request to DTO
            com.finsync.bankingsystem.gateway.dto.WithdrawDto.WithdrawRequest dtoRequest =
                com.finsync.bankingsystem.gateway.dto.WithdrawDto.WithdrawRequest.builder()
                    .sessionToken(request.getSessionToken())
                    .atmId(request.getAtmId())
                    .amount(java.math.BigDecimal.valueOf(request.getAmount()))
                    .build();
            
            // Call existing service logic
            com.finsync.bankingsystem.gateway.dto.WithdrawDto.WithdrawResponse dtoResponse =
                transactionService.withdraw(dtoRequest, request.getIdempotencyKey());
            
            // Convert DTO response to gRPC response
            boolean success = "SUCCESS".equals(dtoResponse.getStatus()) || "COMPLETED".equals(dtoResponse.getStatus());
            WithdrawResponse response = WithdrawResponse.newBuilder()
                .setSuccess(success)
                .setTransactionId(dtoResponse.getTransactionId())
                .setStatus(dtoResponse.getStatus())
                .setMessage(dtoResponse.getMessage())
                .setBalance(dtoResponse.getBalanceAfter().doubleValue())
                .setTimestamp(System.currentTimeMillis())
                .setAccountNumber("") // Not available in current DTO
                .setAmount(dtoResponse.getAmount().doubleValue())
                .build();
            
            responseObserver.onNext(response);
            responseObserver.onCompleted();
            
        } catch (Exception e) {
            log.error("Withdraw failed", e);
            responseObserver.onError(Status.INTERNAL
                .withDescription(e.getMessage())
                .withCause(e)
                .asRuntimeException());
        }
    }
    
    @Override
    public void deposit(DepositRequest request, StreamObserver<DepositResponse> responseObserver) {
        try {
            log.info("gRPC Deposit called: sessionToken={}, atmId={}, amount={}",
                request.getSessionToken(), request.getAtmId(), request.getAmount());
            
            // Convert gRPC request to DTO
            com.finsync.bankingsystem.gateway.dto.DepositDto.DepositRequest dtoRequest =
                com.finsync.bankingsystem.gateway.dto.DepositDto.DepositRequest.builder()
                    .sessionToken(request.getSessionToken())
                    .atmId(request.getAtmId())
                    .amount(java.math.BigDecimal.valueOf(request.getAmount()))
                    .build();
            
            // Call existing service logic
            com.finsync.bankingsystem.gateway.dto.DepositDto.DepositResponse dtoResponse =
                transactionService.deposit(dtoRequest, request.getIdempotencyKey());
            
            // Convert DTO response to gRPC response
            boolean success = "SUCCESS".equals(dtoResponse.getStatus()) || "COMPLETED".equals(dtoResponse.getStatus());
            DepositResponse response = DepositResponse.newBuilder()
                .setSuccess(success)
                .setTransactionId(dtoResponse.getTransactionId())
                .setStatus(dtoResponse.getStatus())
                .setMessage(dtoResponse.getMessage())
                .setBalance(dtoResponse.getBalanceAfter().doubleValue())
                .setTimestamp(System.currentTimeMillis())
                .setAccountNumber("") // Not available in current DTO
                .setAmount(dtoResponse.getAmount().doubleValue())
                .build();
            
            responseObserver.onNext(response);
            responseObserver.onCompleted();
            
        } catch (Exception e) {
            log.error("Deposit failed", e);
            responseObserver.onError(Status.INTERNAL
                .withDescription(e.getMessage())
                .withCause(e)
                .asRuntimeException());
        }
    }
    
    @Override
    public void transfer(TransferRequest request, StreamObserver<TransferResponse> responseObserver) {
        try {
            log.info("gRPC Transfer called: sessionToken={}, atmId={}, recipientAccount={}, amount={}",
                request.getSessionToken(), request.getAtmId(),
                request.getRecipientAccountNumber(), request.getAmount());
            
            // Convert gRPC request to DTO
            com.finsync.bankingsystem.gateway.dto.TransferDto.TransferRequest dtoRequest =
                com.finsync.bankingsystem.gateway.dto.TransferDto.TransferRequest.builder()
                    .sessionToken(request.getSessionToken())
                    .atmId(request.getAtmId())
                    .recipientAccountNumber(request.getRecipientAccountNumber())
                    .recipientBankIfsc(request.getRecipientIfsc())
                    .amount(java.math.BigDecimal.valueOf(request.getAmount()))
                    .currency("INR")
                    .build();
            
            // Call existing service logic
            com.finsync.bankingsystem.gateway.dto.TransferDto.TransferResponse dtoResponse =
                transactionService.transfer(dtoRequest, request.getIdempotencyKey());
            
            // Convert DTO response to gRPC response
            boolean success = dtoResponse.getStatus() == com.finsync.bankingsystem.gateway.domain.model.Transaction.TransactionStatus.APPROVED;
            TransferResponse response = TransferResponse.newBuilder()
                .setSuccess(success)
                .setTransactionId(dtoResponse.getTransactionId())
                .setStatus(dtoResponse.getStatus().name())
                .setMessage(dtoResponse.getMessage())
                .setBalance(dtoResponse.getBalanceAfter().doubleValue())
                .setTimestamp(System.currentTimeMillis())
                .setSenderAccount("") // Not available in current DTO
                .setRecipientAccount(dtoResponse.getRecipientAccountNumber())
                .setAmount(dtoResponse.getAmount().doubleValue())
                .build();
            
            responseObserver.onNext(response);
            responseObserver.onCompleted();
            
        } catch (Exception e) {
            log.error("Transfer failed", e);
            responseObserver.onError(Status.INTERNAL
                .withDescription(e.getMessage())
                .withCause(e)
                .asRuntimeException());
        }
    }
    
    @Override
    public void getBalance(BalanceRequest request, StreamObserver<BalanceResponse> responseObserver) {
        try {
            log.info("gRPC GetBalance called: sessionToken={}, atmId={}",
                request.getSessionToken(), request.getAtmId());
            
            // Call existing service logic
            com.finsync.bankingsystem.gateway.dto.BalanceResponse dtoResponse =
                transactionService.getBalance(request.getSessionToken(), request.getAtmId());
            
            // Convert DTO response to gRPC response
            BalanceResponse response = BalanceResponse.newBuilder()
                .setAvailableBalance(dtoResponse.getAvailableBalance().doubleValue())
                .setTotalBalance(dtoResponse.getBalance().doubleValue())
                .setHoldAmount(dtoResponse.getHoldAmount().doubleValue())
                .setAccountType(dtoResponse.getAccountType())
                .setAccountNumber(dtoResponse.getAccountNumber())
                .setCurrency(dtoResponse.getCurrency())
                .build();
            
            responseObserver.onNext(response);
            responseObserver.onCompleted();
            
        } catch (Exception e) {
            log.error("GetBalance failed", e);
            
            if (e.getMessage() != null && e.getMessage().contains("SESSION_EXPIRED")) {
                responseObserver.onError(Status.UNAUTHENTICATED
                    .withDescription(e.getMessage())
                    .withCause(e)
                    .asRuntimeException());
            } else {
                responseObserver.onError(Status.INTERNAL
                    .withDescription(e.getMessage())
                    .withCause(e)
                    .asRuntimeException());
            }
        }
    }
    
    @Override
    public void changePin(PinChangeRequest request, StreamObserver<PinChangeResponse> responseObserver) {
        try {
            log.info("gRPC ChangePin called: sessionToken={}, atmId={}",
                request.getSessionToken(), request.getAtmId());
            
            // Convert gRPC request to DTO
            com.finsync.bankingsystem.gateway.dto.PinChangeDto.PinChangeRequest dtoRequest =
                com.finsync.bankingsystem.gateway.dto.PinChangeDto.PinChangeRequest.builder()
                    .sessionToken(request.getSessionToken())
                    .atmId(request.getAtmId())
                    .oldPin(request.getOldPin())
                    .newPin(request.getNewPin())
                    .build();
            
            // Call existing service logic
            com.finsync.bankingsystem.gateway.dto.PinChangeDto.PinChangeResponse dtoResponse =
                transactionService.changePIN(dtoRequest);
            
            // Convert DTO response to gRPC response
            boolean success = "SUCCESS".equals(dtoResponse.getStatus());
            PinChangeResponse response = PinChangeResponse.newBuilder()
                .setSuccess(success)
                .setStatus(dtoResponse.getStatus())
                .setMessage(dtoResponse.getMessage())
                .build();
            
            responseObserver.onNext(response);
            responseObserver.onCompleted();
            
        } catch (Exception e) {
            log.error("ChangePin failed", e);
            
            if (e.getMessage() != null && (e.getMessage().contains("SESSION_EXPIRED") || 
                                           e.getMessage().contains("INCORRECT") ||
                                           e.getMessage().contains("PIN"))) {
                responseObserver.onError(Status.UNAUTHENTICATED
                    .withDescription(e.getMessage())
                    .withCause(e)
                    .asRuntimeException());
            } else {
                responseObserver.onError(Status.INTERNAL
                    .withDescription(e.getMessage())
                    .withCause(e)
                    .asRuntimeException());
            }
        }
    }
}
