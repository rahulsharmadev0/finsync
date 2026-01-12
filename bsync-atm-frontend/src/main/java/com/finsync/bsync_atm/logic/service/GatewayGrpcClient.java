package com.finsync.bsync_atm.logic.service;

import com.finsync.bsync_atm.logic.config.AtmConfig;
import com.finsync.bsync_atm.logic.exception.AuthenticationException;
import com.finsync.bsync_atm.logic.exception.NetworkException;
import com.finsync.bankingsystem.gateway.grpc.atm.*;
import io.grpc.ManagedChannel;
import io.grpc.ManagedChannelBuilder;
import io.grpc.Status;
import io.grpc.StatusRuntimeException;
import org.springframework.beans.factory.DisposableBean;

/**
 * gRPC client for Gateway service.
 * Refactored using Template Method pattern for robust exception handling.
 */
public class GatewayGrpcClient implements DisposableBean {

    private final ManagedChannel channel;
    private final AtmServiceGrpc.AtmServiceBlockingStub blockingStub;
    private final AtmManagementServiceGrpc.AtmManagementServiceBlockingStub atmManagementStub;

    public GatewayGrpcClient() {
        this.channel = ManagedChannelBuilder
                .forAddress(AtmConfig.INSTANCE.getGrpcHost(), AtmConfig.INSTANCE.getGrpcPort())
                .usePlaintext()
                .build();
        this.blockingStub = AtmServiceGrpc.newBlockingStub(channel);
        this.atmManagementStub = AtmManagementServiceGrpc.newBlockingStub(channel);
    }

    // ============================================================================
    // Core Template Method Pattern
    // ============================================================================

    @FunctionalInterface
    private interface GrpcAction<T> {
        T run() throws StatusRuntimeException;
    }

    private <T> T executeGrpc(GrpcAction<T> action) throws AuthenticationException, NetworkException {
        try {
            return action.run();
        } catch (StatusRuntimeException e) {
            handleGrpcException(e);
            return null; // Unreachable as handleGrpcException throws
        }
    }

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

    // ============================================================================
    // Public API (Transactional)
    // ============================================================================

    public AuthInitResponse initAuth(AuthInitRequest request) throws AuthenticationException, NetworkException {
        return executeGrpc(() -> blockingStub.initAuth(request));
    }

    public BalanceResponse getBalance(BalanceRequest request) throws AuthenticationException, NetworkException {
        return executeGrpc(() -> blockingStub.getBalance(request));
    }

    public WithdrawResponse withdraw(WithdrawRequest request) throws AuthenticationException, NetworkException {
        return executeGrpc(() -> blockingStub.withdraw(request));
    }

    public DepositResponse deposit(DepositRequest request) throws AuthenticationException, NetworkException {
        return executeGrpc(() -> blockingStub.deposit(request));
    }

    public TransferResponse transfer(TransferRequest request) throws AuthenticationException, NetworkException {
        return executeGrpc(() -> blockingStub.transfer(request));
    }

    public PinChangeResponse changePin(PinChangeRequest request) throws AuthenticationException, NetworkException {
        return executeGrpc(() -> blockingStub.changePin(request));
    }

    public MiniStatementResponse getMiniStatement(String sessionId, String encryptedPin, int daysAgo)
            throws AuthenticationException, NetworkException {
        return executeGrpc(() -> blockingStub.getMiniStatement(MiniStatementRequest.newBuilder()
                .setSessionToken(sessionId)
                .setEncryptedPin(encryptedPin)
                .setDaysAgo(daysAgo)
                .build()));
    }

    public EndSessionResponse endSession(EndSessionRequest request) throws AuthenticationException, NetworkException {
        return executeGrpc(() -> blockingStub.endSession(request));
    }

    // ============================================================================
    // Public API (Management)
    // ============================================================================

    public ListATMsResponse listAvailableATMs(ListATMsRequest request) throws NetworkException {
        try {
            return atmManagementStub.listAvailableATMs(request);
        } catch (StatusRuntimeException e) {
            throw new NetworkException("Failed to list ATMs: " + extractError(e));
        }
    }

    public ATMStatusResponse getATMStatus(String atmId) throws NetworkException {
        try {
            return atmManagementStub.getATMStatus(ATMStatusRequest.newBuilder().setAtmId(atmId).build());
        } catch (StatusRuntimeException e) {
            throw new NetworkException("Failed to get ATM status: " + extractError(e));
        }
    }

    public BindATMResponse bindATM(String atmId, String machineId) throws NetworkException {
        try {
            return atmManagementStub.bindATM(BindATMRequest.newBuilder()
                    .setAtmId(atmId)
                    .setMachineId(machineId)
                    .build());
        } catch (StatusRuntimeException e) {
            throw new NetworkException("Failed to bind ATM: " + extractError(e));
        }
    }

    public UnbindATMResponse unbindATM(String atmId, String machineId) throws NetworkException {
        try {
            return atmManagementStub.unbindATM(UnbindATMRequest.newBuilder()
                    .setAtmId(atmId)
                    .setMachineId(machineId)
                    .build());
        } catch (StatusRuntimeException e) {
            throw new NetworkException("Failed to unbind ATM: " + extractError(e));
        }
    }

    public HeartbeatResponse heartbeatBinding(String atmId, String machineId) throws NetworkException {
        try {
            return atmManagementStub.heartbeatBinding(HeartbeatRequest.newBuilder()
                    .setAtmId(atmId)
                    .setMachineId(machineId)
                    .build());
        } catch (StatusRuntimeException e) {
            throw new NetworkException("Failed to send heartbeat: " + extractError(e));
        }
    }

    public UpdateCapabilitiesResponse updateATMCapabilities(String atmId, String machineId, boolean withdrawal,
            boolean deposit, boolean balance, boolean miniStmt, boolean pinChange) throws NetworkException {
        try {
            return atmManagementStub.updateATMCapabilities(UpdateCapabilitiesRequest.newBuilder()
                    .setAtmId(atmId)
                    .setMachineId(machineId)
                    .setCashWithdrawalEnabled(withdrawal)
                    .setCashDepositEnabled(deposit)
                    .setBalanceInquiryEnabled(balance)
                    .setMiniStatementEnabled(miniStmt)
                    .setPinChangeEnabled(pinChange)
                    .build());
        } catch (StatusRuntimeException e) {
            throw new NetworkException("Failed to update ATM capabilities: " + extractError(e));
        }
    }

    private String extractError(StatusRuntimeException e) {
        return e.getStatus().getDescription() != null ? e.getStatus().getDescription() : "Unknown error";
    }

    @Override
    public void destroy() {
        if (channel != null && !channel.isShutdown()) {
            channel.shutdown();
        }
    }
}
