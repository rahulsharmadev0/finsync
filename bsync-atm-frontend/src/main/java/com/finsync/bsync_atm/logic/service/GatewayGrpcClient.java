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
 * gRPC client for Gateway service - communicates with banking backend.
 * Uses proto-generated request/response classes directly (no DTOs).
 * Now a Spring-managed singleton bean with proper cleanup.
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

    // ============================================================================
    // ATM Management Operations
    // ============================================================================

    /**
     * List available ATMs with optional filtering.
     * 
     * @param request ListATMsRequest with optional filters (status, type, IFSC)
     * @return ListATMsResponse with list of available ATMs
     * @throws NetworkException if connection fails
     */
    public ListATMsResponse listAvailableATMs(ListATMsRequest request) throws NetworkException {
        try {
            return atmManagementStub.listAvailableATMs(request);
        } catch (StatusRuntimeException e) {
            throw new NetworkException("Failed to list ATMs: " +
                    (e.getStatus().getDescription() != null ? e.getStatus().getDescription() : "Unknown error"));
        }
    }

    /**
     * Get detailed status of a specific ATM.
     * 
     * @param atmId The ATM ID to query
     * @return ATMStatusResponse with ATM details
     * @throws NetworkException if connection fails
     */
    public ATMStatusResponse getATMStatus(String atmId) throws NetworkException {
        try {
            ATMStatusRequest request = ATMStatusRequest.newBuilder()
                    .setAtmId(atmId)
                    .build();
            return atmManagementStub.getATMStatus(request);
        } catch (StatusRuntimeException e) {
            throw new NetworkException("Failed to get ATM status: " +
                    (e.getStatus().getDescription() != null ? e.getStatus().getDescription() : "Unknown error"));
        }
    }

    // ============================================================================
    // ATM Binding Operations (Distributed Terminal-to-ATM Locking)
    // ============================================================================

    /**
     * Bind this terminal to an ATM (distributed lock).
     * Uses server-side database locking to prevent race conditions.
     * This method is idempotent - safe to call multiple times.
     * 
     * @param atmId     The ATM ID to bind
     * @param machineId This terminal's unique machine identifier
     * @return BindATMResponse with binding status
     * @throws NetworkException if connection fails
     */
    public BindATMResponse bindATM(String atmId, String machineId) throws NetworkException {
        try {
            BindATMRequest request = BindATMRequest.newBuilder()
                    .setAtmId(atmId)
                    .setMachineId(machineId)
                    .build();
            return atmManagementStub.bindATM(request);
        } catch (StatusRuntimeException e) {
            throw new NetworkException("Failed to bind ATM: " +
                    (e.getStatus().getDescription() != null ? e.getStatus().getDescription() : "Unknown error"));
        }
    }

    /**
     * Unbind this terminal from an ATM.
     * Should be called during graceful shutdown or when switching ATMs.
     * 
     * @param atmId     The ATM ID to unbind
     * @param machineId This terminal's unique machine identifier
     * @return UnbindATMResponse with unbind result
     * @throws NetworkException if connection fails
     */
    public UnbindATMResponse unbindATM(String atmId, String machineId) throws NetworkException {
        try {
            UnbindATMRequest request = UnbindATMRequest.newBuilder()
                    .setAtmId(atmId)
                    .setMachineId(machineId)
                    .build();
            return atmManagementStub.unbindATM(request);
        } catch (StatusRuntimeException e) {
            throw new NetworkException("Failed to unbind ATM: " +
                    (e.getStatus().getDescription() != null ? e.getStatus().getDescription() : "Unknown error"));
        }
    }

    /**
     * Send heartbeat to maintain ATM binding.
     * Must be called periodically to prevent stale binding cleanup.
     * 
     * @param atmId     The bound ATM ID
     * @param machineId This terminal's unique machine identifier
     * @return HeartbeatResponse with next heartbeat timing
     * @throws NetworkException if connection fails
     */
    public HeartbeatResponse heartbeatBinding(String atmId, String machineId) throws NetworkException {
        try {
            HeartbeatRequest request = HeartbeatRequest.newBuilder()
                    .setAtmId(atmId)
                    .setMachineId(machineId)
                    .build();
            return atmManagementStub.heartbeatBinding(request);
        } catch (StatusRuntimeException e) {
            throw new NetworkException("Failed to send heartbeat: " +
                    (e.getStatus().getDescription() != null ? e.getStatus().getDescription() : "Unknown error"));
        }
    }

    /**
     * Update ATM capabilities (enable/disable services).
     * Only authorized if this terminal has an active binding to the ATM.
     * 
     * @param atmId                   The ATM ID to update
     * @param machineId               This terminal's unique machine identifier
     * @param withdrawalEnabled       Enable/disable cash withdrawal
     * @param depositEnabled          Enable/disable cash deposit
     * @param balanceInquiryEnabled   Enable/disable balance inquiry
     * @param miniStatementEnabled    Enable/disable mini statement
     * @param pinChangeEnabled        Enable/disable PIN change
     * @return UpdateCapabilitiesResponse with update result and updated ATM info
     * @throws NetworkException if connection fails
     */
    public UpdateCapabilitiesResponse updateATMCapabilities(
            String atmId,
            String machineId,
            boolean withdrawalEnabled,
            boolean depositEnabled,
            boolean balanceInquiryEnabled,
            boolean miniStatementEnabled,
            boolean pinChangeEnabled) throws NetworkException {
        try {
            UpdateCapabilitiesRequest request = UpdateCapabilitiesRequest.newBuilder()
                    .setAtmId(atmId)
                    .setMachineId(machineId)
                    .setCashWithdrawalEnabled(withdrawalEnabled)
                    .setCashDepositEnabled(depositEnabled)
                    .setBalanceInquiryEnabled(balanceInquiryEnabled)
                    .setMiniStatementEnabled(miniStatementEnabled)
                    .setPinChangeEnabled(pinChangeEnabled)
                    .build();
            return atmManagementStub.updateATMCapabilities(request);
        } catch (StatusRuntimeException e) {
            throw new NetworkException("Failed to update ATM capabilities: " +
                    (e.getStatus().getDescription() != null ? e.getStatus().getDescription() : "Unknown error"));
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
     * Called by Spring on application shutdown.
     */
    @Override
    public void destroy() {
        if (channel != null && !channel.isShutdown()) {
            channel.shutdown();
        }
    }
}
