package com.finsync.bankingsystem.gateway.atm.grpc;

import com.finsync.bankingsystem.gateway.domain.entity.AtmSession;
import com.finsync.bankingsystem.gateway.domain.repository.AtmSessionRepository;
import com.finsync.bankingsystem.gateway.atm.dto.AuthInitDto;
import com.finsync.bankingsystem.gateway.core.exception.ApiException;
import com.finsync.bankingsystem.gateway.atm.exception.AtmException;
import com.finsync.bankingsystem.gateway.feature.card.CardException;
import com.finsync.bankingsystem.gateway.feature.card.CardNetworkException;
import com.finsync.bankingsystem.gateway.atm.grpc.AtmGrpcMapper;
import com.finsync.bankingsystem.gateway.atm.service.AtmAuthService;
import com.finsync.bankingsystem.gateway.atm.service.AtmTransactionService;

// gRPC imports - generated from proto files
import com.finsync.bankingsystem.gateway.grpc.atm.AuthInitRequest;
import com.finsync.bankingsystem.gateway.grpc.atm.AuthInitResponse;
import com.finsync.bankingsystem.gateway.grpc.atm.BalanceRequest;
import com.finsync.bankingsystem.gateway.grpc.atm.BalanceResponse;
import com.finsync.bankingsystem.gateway.grpc.atm.DepositRequest;
import com.finsync.bankingsystem.gateway.grpc.atm.DepositResponse;
import com.finsync.bankingsystem.gateway.grpc.atm.EndSessionRequest;
import com.finsync.bankingsystem.gateway.grpc.atm.EndSessionResponse;
import com.finsync.bankingsystem.gateway.grpc.atm.PinChangeRequest;
import com.finsync.bankingsystem.gateway.grpc.atm.PinChangeResponse;
import com.finsync.bankingsystem.gateway.grpc.atm.TransactionStatus;
import com.finsync.bankingsystem.gateway.grpc.atm.TransferRequest;
import com.finsync.bankingsystem.gateway.grpc.atm.TransferResponse;
import com.finsync.bankingsystem.gateway.grpc.atm.WithdrawRequest;
import com.finsync.bankingsystem.gateway.grpc.atm.WithdrawResponse;
import com.finsync.bankingsystem.gateway.grpc.atm.AtmServiceGrpc;

import io.grpc.Status;
import io.grpc.stub.StreamObserver;
import jakarta.validation.ConstraintViolation;
import jakarta.validation.Validator;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import net.devh.boot.grpc.server.service.GrpcService;

import java.util.Set;
import java.util.stream.Collectors;

/**
 * gRPC Service Implementation for ATM operations.
 * NEW FLOW: Implements single-step authentication with PIN validation per
 * transaction.
 * UPDATED: Now uses MapStruct for DTO mapping and Bean Validation for
 * validation.
 * 
 * Flow:
 * 1. InitAuth - Validates card and creates session immediately
 * 2. Withdraw/Deposit/Transfer - Requires session_token + encrypted_pin
 * 3. GetBalance - Requires session_token + encrypted_pin
 * 4. ChangePin - Requires session_token + encrypted pins
 * 5. EndSession - Closes the session
 * 
 * All business logic remains in the service layer - this is purely a protocol
 * adapter.
 */
@Slf4j
@GrpcService
@RequiredArgsConstructor
public class AtmGrpcServiceImpl extends AtmServiceGrpc.AtmServiceImplBase {

    private final AtmAuthService authService;
    private final AtmTransactionService transactionService;
    private final AtmSessionRepository sessionRepository;
    // Using static mapper methods now (AtmGrpcMapper)
    private final Validator validator; // Bean Validation validator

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

            // Convert gRPC request to DTO using manual mapper
            AuthInitDto.AuthInitRequestDto dtoRequest = AtmGrpcMapper.toDto(request);

            // Validate DTO
            validateDto(dtoRequest);

            // Call service logic - NEW: now creates session immediately
            var dtoResponse = authService.initAuth(dtoRequest, null);

            // Convert DTO response to gRPC response using manual mapper
            AuthInitResponse response = AtmGrpcMapper.toGrpc(dtoResponse);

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

            // Convert gRPC request to DTO using manual mapper
            var dtoRequest = AtmGrpcMapper.toWithdrawDto(request, atmId);

            // Validate DTO
            validateDto(dtoRequest);

            // Call service logic
            var dtoResponse = transactionService.withdraw(dtoRequest, request.getIdempotencyKey());

            // Convert DTO response to gRPC response using manual mapper
            WithdrawResponse response = AtmGrpcMapper.toWithdrawGrpc(dtoResponse);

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

            // Convert gRPC request to DTO using manual mapper
            var dtoRequest = AtmGrpcMapper.toDepositDto(request, atmId);

            // Validate DTO
            validateDto(dtoRequest);

            // Call service logic
            var dtoResponse = transactionService.deposit(dtoRequest, request.getIdempotencyKey());

            // Convert DTO response to gRPC response using manual mapper
            DepositResponse response = AtmGrpcMapper.toDepositGrpc(dtoResponse);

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

            // Convert gRPC request to DTO using manual mapper
            var dtoRequest = AtmGrpcMapper.toTransferDto(request, atmId);

            // Validate DTO
            validateDto(dtoRequest);

            // Call service logic
            var dtoResponse = transactionService.transfer(dtoRequest, request.getIdempotencyKey());

            // Convert DTO response to gRPC response using manual mapper
            TransferResponse response = AtmGrpcMapper.toTransferGrpc(dtoResponse);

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
            com.finsync.bankingsystem.gateway.atm.dto.BalanceResponseDto dtoResponse = transactionService.getBalance(
                    request.getSessionToken(),
                    atmId,
                    request.getEncryptedPin());

            // Convert DTO response to gRPC response using manual mapper
            BalanceResponse response = AtmGrpcMapper.toBalanceGrpc(dtoResponse);

            log.info("GetBalance successful: accountNumber={}, balance={}",
                    dtoResponse.accountNumber(), dtoResponse.balance());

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

            // Convert gRPC request to DTO using manual mapper
            var dtoRequest = AtmGrpcMapper.toPinChangeDto(request, atmId);

            // Validate DTO
            validateDto(dtoRequest);

            // Call service logic
            var dtoResponse = transactionService.changePIN(dtoRequest);

            // Convert DTO response to gRPC response using manual mapper
            PinChangeResponse response = AtmGrpcMapper.toPinChangeGrpc(dtoResponse);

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

    /**
     * GetMiniStatement - Retrieve last 10 transactions.
     */
    @Override
    public void getMiniStatement(com.finsync.bankingsystem.gateway.grpc.atm.MiniStatementRequest request,
            StreamObserver<com.finsync.bankingsystem.gateway.grpc.atm.MiniStatementResponse> responseObserver) {
        try {
            log.info("gRPC GetMiniStatement called: sessionToken={}", request.getSessionToken());

            String atmId = getAtmIdFromSession(request.getSessionToken());

            // Call service
            com.finsync.bankingsystem.gateway.atm.dto.MiniStatementDto.ResponseDto dtoResponse = transactionService
                    .getMiniStatement(
                            AtmGrpcMapper.toMiniStatementDto(request, atmId));

            // Convert DTO response to gRPC response
            com.finsync.bankingsystem.gateway.grpc.atm.MiniStatementResponse response = AtmGrpcMapper
                    .toMiniStatementGrpc(dtoResponse);

            log.info("GetMiniStatement successful: requestId={}", dtoResponse.getRequestId());

            responseObserver.onNext(response);
            responseObserver.onCompleted();

        } catch (Exception e) {
            log.error("GetMiniStatement failed: sessionToken={}, error={}",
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
     * Validate DTO using Bean Validation.
     * Throws jakarta.validation.ConstraintViolationException if validation fails.
     */
    private <T> void validateDto(T dto) {
        Set<ConstraintViolation<T>> violations = validator.validate(dto);
        if (!violations.isEmpty()) {
            String errorMsg = violations.stream()
                    .map(v -> v.getPropertyPath() + ": " + v.getMessage())
                    .collect(Collectors.joining(", "));
            throw new jakarta.validation.ConstraintViolationException(
                    "Validation failed: " + errorMsg, violations);
        }
    }

    /**
     * Map exception to appropriate gRPC Status with enhanced custom exception
     * handling.
     * Now uses specific exception types instead of parsing error messages.
     */
    private Status mapExceptionToGrpcStatus(Exception e) {

        // Check for ApiException (wrapped or direct)
        ApiException apiException = null;
        if (e instanceof ApiException.Wrapper) {
            apiException = ((ApiException.Wrapper) e).getApiException();
        } else if (e instanceof ApiException) {
            apiException = (ApiException) e;
        }

        if (apiException != null) {
            // Handle specific AtmException cases
            if (apiException instanceof AtmException) {
                return switch ((AtmException) apiException) {
                    case CARD_NOT_FOUND -> Status.NOT_FOUND.withDescription(e.getMessage()).withCause(e);
                    case INVALID_PIN, SESSION_EXPIRED ->
                        Status.UNAUTHENTICATED.withDescription(e.getMessage()).withCause(e);
                    case CARD_BLOCKED, ATM_LOCKED ->
                        Status.PERMISSION_DENIED.withDescription(e.getMessage()).withCause(e);
                    case INSUFFICIENT_FUNDS -> Status.FAILED_PRECONDITION.withDescription(e.getMessage()).withCause(e);
                    case ATM_OUT_OF_CASH -> Status.RESOURCE_EXHAUSTED.withDescription(e.getMessage()).withCause(e);
                    case TRANSACTION_FAILED, INVALID_AMOUNT ->
                        Status.INVALID_ARGUMENT.withDescription(e.getMessage()).withCause(e);
                    default -> Status.INTERNAL.withDescription(e.getMessage()).withCause(e);
                };
            }

            // Handle CardException cases
            if (apiException instanceof CardException) {
                return switch ((CardException) apiException) {
                    case CARD_NOT_FOUND, NO_CARDS_FOUND ->
                        Status.NOT_FOUND.withDescription(e.getMessage()).withCause(e);
                    case CARD_BLOCKED, CARD_NOT_ACTIVE, CARD_SUSPENDED, CARD_PENDING_ACTIVATION ->
                        Status.PERMISSION_DENIED.withDescription(e.getMessage()).withCause(e);
                    case INCORRECT_PIN -> Status.UNAUTHENTICATED.withDescription(e.getMessage()).withCause(e);
                    default -> Status.INVALID_ARGUMENT.withDescription(e.getMessage()).withCause(e);
                };
            }

            // Handle CardNetworkException cases
            if (apiException instanceof CardNetworkException) {
                return switch ((CardNetworkException) apiException) {
                    case CONNECTION_FAILED, TIMEOUT, SERVICE_UNAVAILABLE ->
                        Status.UNAVAILABLE.withDescription(e.getMessage()).withCause(e);
                    case DECLINED -> Status.INVALID_ARGUMENT.withDescription(e.getMessage()).withCause(e);
                    case INVALID_RESPONSE -> Status.INTERNAL.withDescription(e.getMessage()).withCause(e);
                };
            }

            // Fallback generic mapping based on HTTP status if available
            if (apiException.getHttpStatus().is4xxClientError()) {
                return Status.INVALID_ARGUMENT.withDescription(e.getMessage()).withCause(e);
            } else {
                return Status.INTERNAL.withDescription(e.getMessage()).withCause(e);
            }
        }

        // Fallback for other exceptions
        String message = e.getMessage();

        if (message == null) {
            return Status.INTERNAL.withDescription("Internal server error").withCause(e);
        }

        // Handle Bean Validation errors
        if (e instanceof jakarta.validation.ConstraintViolationException) {
            return Status.INVALID_ARGUMENT
                    .withDescription("Validation failed: " + message)
                    .withCause(e);
        }

        return Status.INTERNAL.withDescription(message).withCause(e);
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
