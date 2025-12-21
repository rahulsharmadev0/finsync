package com.finsync.bsync_atm.logic.service;

import com.finsync.bsync_atm.logic.config.AtmConfig;
import com.finsync.bsync_atm.logic.exception.AuthenticationException;
import com.finsync.bsync_atm.logic.exception.NetworkException;
import com.finsync.bankingsystem.gateway.grpc.atm.*;
import io.grpc.ManagedChannel;
import io.grpc.ManagedChannelBuilder;
import io.grpc.Status;
import io.grpc.StatusRuntimeException;

/**
 * gRPC client for Gateway service - communicates with banking backend.
 * Uses proto-generated request/response classes directly (no DTOs).
 */
public class GatewayGrpcClient {

    private static GatewayGrpcClient instance;
    private final ManagedChannel channel;
    private final AtmServiceGrpc.AtmServiceBlockingStub blockingStub;

    private GatewayGrpcClient() {
        AtmConfig config = AtmConfig.getInstance();
        this.channel = ManagedChannelBuilder
                .forAddress(config.getGrpcHost(), config.getGrpcPort())
                .usePlaintext()
                .build();
        this.blockingStub = AtmServiceGrpc.newBlockingStub(channel);
    }

    public static synchronized GatewayGrpcClient getInstance() {
        if (instance == null) {
            instance = new GatewayGrpcClient();
        }
        return instance;
    }

    /**
     * Initialize authentication - verify card details and get session token.
     * 
     * @param request AuthInitRequest with card details
     * @return AuthInitResponse with session token and card/account info
     * @throws AuthenticationException if card is invalid
     * @throws NetworkException        if connection fails
     */
    public AuthInitResponse initAuth(AuthInitRequest request) throws AuthenticationException, NetworkException {
        try {
            return blockingStub.initAuth(request);
        } catch (StatusRuntimeException e) {
            handleGrpcException(e);
            return null; // Never reached
        }
    }

    /**
     * Get account balance.
     * 
     * @param request BalanceRequest with session token and encrypted PIN
     * @return BalanceResponse with balance amounts
     * @throws AuthenticationException if session invalid or PIN incorrect
     * @throws NetworkException        if connection fails
     */
    public BalanceResponse getBalance(BalanceRequest request) throws AuthenticationException, NetworkException {
        try {
            return blockingStub.getBalance(request);
        } catch (StatusRuntimeException e) {
            handleGrpcException(e);
            return null;
        }
    }

    /**
     * Withdraw cash.
     * 
     * @param request WithdrawRequest with session token, encrypted PIN, and amount
     * @return WithdrawResponse with transaction status and details
     * @throws AuthenticationException if session invalid or PIN incorrect
     * @throws NetworkException        if connection fails
     */
    public WithdrawResponse withdraw(WithdrawRequest request) throws AuthenticationException, NetworkException {
        try {
            return blockingStub.withdraw(request);
        } catch (StatusRuntimeException e) {
            handleGrpcException(e);
            return null;
        }
    }

    /**
     * Deposit cash.
     * 
     * @param request DepositRequest with session token, encrypted PIN, and amount
     * @return DepositResponse with transaction status and details
     * @throws AuthenticationException if session invalid or PIN incorrect
     * @throws NetworkException        if connection fails
     */
    public DepositResponse deposit(DepositRequest request) throws AuthenticationException, NetworkException {
        try {
            return blockingStub.deposit(request);
        } catch (StatusRuntimeException e) {
            handleGrpcException(e);
            return null;
        }
    }

    /**
     * Transfer funds to another account.
     * 
     * @param request TransferRequest with session token, encrypted PIN, target
     *                account, and amount
     * @return TransferResponse with transaction status and details
     * @throws AuthenticationException if session invalid or PIN incorrect
     * @throws NetworkException        if connection fails
     */
    public TransferResponse transfer(TransferRequest request) throws AuthenticationException, NetworkException {
        try {
            return blockingStub.transfer(request);
        } catch (StatusRuntimeException e) {
            handleGrpcException(e);
            return null;
        }
    }

    /**
     * Change PIN.
     * 
     * @param request PinChangeRequest with session token, old PIN, and new PIN
     * @return PinChangeResponse with operation status
     * @throws AuthenticationException if session invalid or old PIN incorrect
     * @throws NetworkException        if connection fails
     */
    public PinChangeResponse changePin(PinChangeRequest request) throws AuthenticationException, NetworkException {
        try {
            return blockingStub.changePin(request);
        } catch (StatusRuntimeException e) {
            handleGrpcException(e);
            return null;
        }
    }

    /**
     * End ATM session.
     * 
     * @param request EndSessionRequest with session token
     * @return EndSessionResponse confirming session end
     * @throws NetworkException if connection fails
     */
    /**
     * Get mini statement.
     * 
     * @param sessionId    The current session token.
     * @param encryptedPin The encrypted PIN for authentication.
     * @param daysAgo      The number of days back to fetch transactions.
     * @return MiniStatementResponse with transaction history
     * @throws AuthenticationException if session invalid or PIN incorrect
     * @throws NetworkException        if connection fails
     */
    public MiniStatementResponse getMiniStatement(String sessionId, String encryptedPin, int daysAgo)
            throws AuthenticationException, NetworkException {
        try {
            MiniStatementRequest request = MiniStatementRequest.newBuilder()
                    .setSessionToken(sessionId)
                    .setEncryptedPin(encryptedPin)
                    .setDaysAgo(daysAgo)
                    .build();
            return blockingStub.getMiniStatement(request);
        } catch (StatusRuntimeException e) {
            handleGrpcException(e);
            return null;
        }
    }

    /**
     * End ATM session.
     * 
     * @param request EndSessionRequest with session token
     * @return EndSessionResponse confirming session end
     * @throws NetworkException if connection fails
     */
    public EndSessionResponse endSession(EndSessionRequest request) throws AuthenticationException, NetworkException {
        try {
            return blockingStub.endSession(request);
        } catch (StatusRuntimeException e) {
            handleGrpcException(e);
            return null;
        }
    }

    /**
     * Handle gRPC exceptions and convert to application exceptions.
     */
    private void handleGrpcException(StatusRuntimeException e) throws AuthenticationException, NetworkException {
        Status status = e.getStatus();
        String description = status.getDescription() != null ? status.getDescription() : "Unknown error";

        switch (status.getCode()) {
            case UNAUTHENTICATED:
            case PERMISSION_DENIED:
            case INVALID_ARGUMENT:
                throw new AuthenticationException(description);
            case UNAVAILABLE:
            case DEADLINE_EXCEEDED:
                throw new NetworkException("Service unavailable: " + description);
            case INTERNAL:
                throw new NetworkException("Internal server error: " + description);
            default:
                throw new NetworkException("gRPC error: " + description);
        }
    }

    /**
     * Shutdown the gRPC channel.
     */
    public void shutdown() {
        if (channel != null && !channel.isShutdown()) {
            channel.shutdown();
        }
    }
}
