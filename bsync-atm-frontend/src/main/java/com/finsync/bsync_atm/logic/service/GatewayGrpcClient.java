package com.finsync.bsync_atm.logic.service;

import com.finsync.bsync_atm.logic.config.AtmConfig;
import com.finsync.bsync_atm.logic.exception.AuthenticationException;
import com.finsync.bsync_atm.logic.exception.NetworkException;
import com.finsync.bankingsystem.gateway.grpc.atm.*;
import io.grpc.ManagedChannel;
import io.grpc.ManagedChannelBuilder;
import io.grpc.Status;
import io.grpc.StatusRuntimeException;

import java.math.BigDecimal;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.util.concurrent.TimeUnit;

/**
 * gRPC Client for Gateway API communication.
 * Handles all gRPC calls to the backend gateway service.
 * Replaces HTTP REST communication with high-performance gRPC.
 */
public class GatewayGrpcClient {
    
    private static GatewayGrpcClient instance;
    
    private final ManagedChannel channel;
    private final AtmServiceGrpc.AtmServiceBlockingStub blockingStub;
    private final AtmConfig config;
    
    private GatewayGrpcClient() {
        this.config = AtmConfig.getInstance();
        
        // Create gRPC channel
        this.channel = ManagedChannelBuilder
            .forAddress(config.getGrpcHost(), config.getGrpcPort())
            .usePlaintext() // TODO: Use TLS in production
            .build();
        
        // Create blocking stub for synchronous calls
        this.blockingStub = AtmServiceGrpc.newBlockingStub(channel);
    }
    
    public static synchronized GatewayGrpcClient getInstance() {
        if (instance == null) {
            instance = new GatewayGrpcClient();
        }
        return instance;
    }
    
    /**
     * Step 1: Initialize authentication - validate card details
     */
    public AuthInitResponseDTO initAuth(AuthInitRequestDTO request) throws NetworkException, AuthenticationException {
        try {
            // Hash CVV before sending for security
            String cvvHash = hashCvv(request.cvv());
            
            // Build gRPC request
            AuthInitRequest grpcRequest = AuthInitRequest.newBuilder()
                .setAtmId(request.atmId())
                .setCardNumber(request.cardNumber())
                .setExpiry(request.expiryDate())
                .setCvvHash(cvvHash)
                .build();
            
            // Call gRPC service
            AuthInitResponse grpcResponse = blockingStub
                .withDeadlineAfter(config.getApiTimeout(), TimeUnit.SECONDS)
                .initAuth(grpcRequest);
            
            // Convert gRPC response to DTO - check status field
            boolean success = "SUCCESS".equalsIgnoreCase(grpcResponse.getStatus());
            if (success) {
                return new AuthInitResponseDTO(
                    success,
                    grpcResponse.getCardHolderName(),
                    grpcResponse.getAccountNumber(),
                    grpcResponse.getCardNumber()
                );
            } else {
                throw new AuthenticationException("Card validation failed: " + grpcResponse.getStatus());
            }
            
        } catch (StatusRuntimeException e) {
            throw handleGrpcException(e, "authentication initialization");
        }
    }
    
    /**
     * Step 2: Verify PIN and create session
     */
    public PinVerificationResponseDTO verifyPin(PinVerificationRequestDTO request) throws NetworkException, AuthenticationException {
        try {
            // Build gRPC request
            PinVerificationRequest grpcRequest = PinVerificationRequest.newBuilder()
                .setAtmId(request.atmId())
                .setCardNumber(request.cardNumber())
                .setPin(request.encryptedPin())
                .setExpiry(request.expiry())
                .build();
            
            // Call gRPC service
            PinVerificationResponse grpcResponse = blockingStub
                .withDeadlineAfter(config.getApiTimeout(), TimeUnit.SECONDS)
                .verifyPin(grpcRequest);
            
            // Convert gRPC response to DTO - check status field
            boolean success = "SUCCESS".equalsIgnoreCase(grpcResponse.getStatus());
            if (success) {
                return new PinVerificationResponseDTO(
                    success,
                    "PIN verified successfully",
                    grpcResponse.getSessionToken(),
                    grpcResponse.getCardHolderName(),
                    grpcResponse.getAccountId()
                );
            } else {
                throw new AuthenticationException("PIN verification failed: " + grpcResponse.getStatus());
            }
            
        } catch (StatusRuntimeException e) {
            throw handleGrpcException(e, "PIN verification");
        }
    }
    
    /**
     * Step 3: Get account balance
     */
    public BalanceResponseDTO getBalance(BalanceRequestDTO request) throws NetworkException, AuthenticationException {
        try {
            // Build gRPC request
            BalanceRequest grpcRequest = BalanceRequest.newBuilder()
                .setSessionToken(request.sessionToken())
                .setAtmId(request.atmId())
                .build();
            
            // Call gRPC service
            BalanceResponse grpcResponse = blockingStub
                .withDeadlineAfter(config.getApiTimeout(), TimeUnit.SECONDS)
                .getBalance(grpcRequest);
            
            // Convert gRPC response to DTO
            return new BalanceResponseDTO(
                true,
                "Balance retrieved successfully",
                BigDecimal.valueOf(grpcResponse.getAvailableBalance()),
                BigDecimal.valueOf(grpcResponse.getTotalBalance()),
                grpcResponse.getAccountNumber()
            );
            
        } catch (StatusRuntimeException e) {
            throw handleGrpcException(e, "balance inquiry");
        }
    }
    
    /**
     * Step 4: Withdraw cash
     */
    public WithdrawResponseDTO withdraw(WithdrawRequestDTO request) throws NetworkException, AuthenticationException {
        try {
            // Build gRPC request
            WithdrawRequest grpcRequest = WithdrawRequest.newBuilder()
                .setSessionToken(request.sessionToken())
                .setAtmId(request.atmId())
                .setAmount(request.amount().doubleValue())
                .setIdempotencyKey(request.idempotencyKey())
                .build();
            
            // Call gRPC service
            WithdrawResponse grpcResponse = blockingStub
                .withDeadlineAfter(config.getApiTimeout(), TimeUnit.SECONDS)
                .withdraw(grpcRequest);
            
            // Convert gRPC response to DTO
            if (grpcResponse.getSuccess()) {
                return new WithdrawResponseDTO(
                    grpcResponse.getSuccess(),
                    grpcResponse.getMessage(),
                    grpcResponse.getTransactionId(),
                    BigDecimal.valueOf(grpcResponse.getBalance())
                );
            } else {
                throw new AuthenticationException(grpcResponse.getMessage());
            }
            
        } catch (StatusRuntimeException e) {
            throw handleGrpcException(e, "withdrawal");
        }
    }
    
    /**
     * Step 5: Deposit cash
     */
    public DepositResponseDTO deposit(DepositRequestDTO request) throws NetworkException, AuthenticationException {
        try {
            // Build gRPC request
            DepositRequest grpcRequest = DepositRequest.newBuilder()
                .setSessionToken(request.sessionToken())
                .setAtmId(request.atmId())
                .setAmount(request.amount().doubleValue())
                .setIdempotencyKey(request.idempotencyKey())
                .build();
            
            // Call gRPC service
            DepositResponse grpcResponse = blockingStub
                .withDeadlineAfter(config.getApiTimeout(), TimeUnit.SECONDS)
                .deposit(grpcRequest);
            
            // Convert gRPC response to DTO
            if (grpcResponse.getSuccess()) {
                return new DepositResponseDTO(
                    grpcResponse.getSuccess(),
                    grpcResponse.getMessage(),
                    grpcResponse.getTransactionId(),
                    BigDecimal.valueOf(grpcResponse.getBalance())
                );
            } else {
                throw new AuthenticationException(grpcResponse.getMessage());
            }
            
        } catch (StatusRuntimeException e) {
            throw handleGrpcException(e, "deposit");
        }
    }
    
    /**
     * Step 6: Transfer funds
     */
    public TransferResponseDTO transfer(TransferRequestDTO request) throws NetworkException, AuthenticationException {
        try {
            // Build gRPC request
            TransferRequest grpcRequest = TransferRequest.newBuilder()
                .setSessionToken(request.sessionToken())
                .setAtmId(request.atmId())
                .setRecipientAccountNumber(request.recipientAccountNumber())
                .setRecipientIfsc(request.recipientIfsc())
                .setAmount(request.amount().doubleValue())
                .setRemarks(request.remarks())
                .setIdempotencyKey(request.idempotencyKey())
                .build();
            
            // Call gRPC service
            TransferResponse grpcResponse = blockingStub
                .withDeadlineAfter(config.getApiTimeout(), TimeUnit.SECONDS)
                .transfer(grpcRequest);
            
            // Convert gRPC response to DTO
            if (grpcResponse.getSuccess()) {
                return new TransferResponseDTO(
                    grpcResponse.getSuccess(),
                    grpcResponse.getMessage(),
                    grpcResponse.getTransactionId(),
                    BigDecimal.valueOf(grpcResponse.getBalance())
                );
            } else {
                throw new AuthenticationException(grpcResponse.getMessage());
            }
            
        } catch (StatusRuntimeException e) {
            throw handleGrpcException(e, "transfer");
        }
    }
    
    /**
     * Step 7: Change PIN
     */
    public PinChangeResponseDTO changePin(PinChangeRequestDTO request) throws NetworkException, AuthenticationException {
        try {
            // Build gRPC request
            PinChangeRequest grpcRequest = PinChangeRequest.newBuilder()
                .setSessionToken(request.sessionToken())
                .setAtmId(request.atmId())
                .setOldPin(request.oldPin())
                .setNewPin(request.newPin())
                .build();
            
            // Call gRPC service
            PinChangeResponse grpcResponse = blockingStub
                .withDeadlineAfter(config.getApiTimeout(), TimeUnit.SECONDS)
                .changePin(grpcRequest);
            
            // Convert gRPC response to DTO
            if (grpcResponse.getSuccess()) {
                return new PinChangeResponseDTO(
                    grpcResponse.getSuccess(),
                    grpcResponse.getMessage()
                );
            } else {
                throw new AuthenticationException(grpcResponse.getMessage());
            }
            
        } catch (StatusRuntimeException e) {
            throw handleGrpcException(e, "PIN change");
        }
    }
    
    /**
     * End ATM session
     */
    public SessionEndResponseDTO endSession(SessionEndRequestDTO request) throws NetworkException {
        try {
            // Build gRPC request
            SessionEndRequest grpcRequest = SessionEndRequest.newBuilder()
                .setSessionToken(request.sessionToken())
                .setAtmId(request.atmId())
                .build();
            
            // Call gRPC service
            SessionEndResponse grpcResponse = blockingStub
                .withDeadlineAfter(config.getApiTimeout(), TimeUnit.SECONDS)
                .endSession(grpcRequest);
            
            // Convert gRPC response to DTO - check status field
            boolean success = "SUCCESS".equalsIgnoreCase(grpcResponse.getStatus());
            return new SessionEndResponseDTO(
                success,
                grpcResponse.getMessage()
            );
            
        } catch (StatusRuntimeException e) {
            // Don't throw exception on session end errors, just log
            System.err.println("Error ending session: " + e.getMessage());
            return new SessionEndResponseDTO(false, "Session end failed");
        }
    }
    
    /**
     * Handle gRPC exceptions and convert to application exceptions
     */
    private NetworkException handleGrpcException(StatusRuntimeException e, String operation) {
        Status.Code code = e.getStatus().getCode();
        String message = e.getStatus().getDescription() != null ? e.getStatus().getDescription() : "";
        
        return switch (code) {
            case UNAVAILABLE -> new NetworkException("Gateway service unavailable during " + operation, e);
            case DEADLINE_EXCEEDED -> new NetworkException("Request timeout during " + operation, e);
            case UNAUTHENTICATED, PERMISSION_DENIED -> 
                new NetworkException("Authentication failed during " + operation, e);
            case INVALID_ARGUMENT -> new NetworkException("Invalid request during " + operation + ": " + message, e);
            default -> new NetworkException("Network error during " + operation + ": " + message, e);
        };
    }
    
    /**
     * Hash CVV using SHA-256 for secure transmission.
     * 
     * @param cvv CVV to hash
     * @return SHA-256 hash as hex string
     */
    private String hashCvv(String cvv) {
        try {
            MessageDigest digest = MessageDigest.getInstance("SHA-256");
            byte[] hash = digest.digest(cvv.getBytes(StandardCharsets.UTF_8));
            
            // Convert byte array to hex string
            StringBuilder hexString = new StringBuilder();
            for (byte b : hash) {
                String hex = Integer.toHexString(0xff & b);
                if (hex.length() == 1) {
                    hexString.append('0');
                }
                hexString.append(hex);
            }
            return hexString.toString();
        } catch (NoSuchAlgorithmException e) {
            throw new RuntimeException("SHA-256 algorithm not available", e);
        }
    }
    
    /**
     * Shutdown the gRPC channel gracefully
     */
    public void shutdown() throws InterruptedException {
        channel.shutdown().awaitTermination(5, TimeUnit.SECONDS);
    }
    
    // ============= DTO Classes =============
    
    public record AuthInitRequestDTO(String atmId, String cardNumber, String expiryDate, String cvv) {}
    public record AuthInitResponseDTO(boolean success, String cardHolderName, String accountNumber, String cardNumber) {}
    
    public record PinVerificationRequestDTO(String atmId, String cardNumber, String encryptedPin, String expiry) {}
    public record PinVerificationResponseDTO(boolean success, String message, String sessionToken, String cardHolderName, String accountNumber) {}
    
    public record BalanceRequestDTO(String sessionToken, String atmId) {}
    public record BalanceResponseDTO(boolean success, String message, BigDecimal availableBalance, BigDecimal totalBalance, String accountNumber) {}
    
    public record WithdrawRequestDTO(String sessionToken, String atmId, BigDecimal amount, String idempotencyKey) {}
    public record WithdrawResponseDTO(boolean success, String message, String transactionId, BigDecimal newBalance) {}
    
    public record DepositRequestDTO(String sessionToken, String atmId, BigDecimal amount, String idempotencyKey) {}
    public record DepositResponseDTO(boolean success, String message, String transactionId, BigDecimal newBalance) {}
    
    public record TransferRequestDTO(String sessionToken, String atmId, String recipientAccountNumber, String recipientIfsc, BigDecimal amount, String remarks, String idempotencyKey) {}
    public record TransferResponseDTO(boolean success, String message, String transactionId, BigDecimal newBalance) {}
    
    public record PinChangeRequestDTO(String sessionToken, String atmId, String oldPin, String newPin) {}
    public record PinChangeResponseDTO(boolean success, String message) {}
    
    public record SessionEndRequestDTO(String sessionToken, String atmId) {}
    public record SessionEndResponseDTO(boolean success, String message) {}
}
