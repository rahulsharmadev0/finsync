package com.finsync.bankingsystem.integration.client;

import com.finsync.bankingsystem.gateway.grpc.atm.*;
import com.finsync.bankingsystem.integration.config.TestConfig;
import io.grpc.ManagedChannel;
import io.grpc.ManagedChannelBuilder;

import java.util.concurrent.TimeUnit;

/**
 * gRPC client for ATM operations integration tests.
 * Handles all ATM gRPC calls to Gateway.
 */
public class AtmGrpcClient {

    private final ManagedChannel channel;
    private final AtmServiceGrpc.AtmServiceBlockingStub blockingStub;

    public AtmGrpcClient() {
        this.channel = ManagedChannelBuilder
                .forAddress(TestConfig.GATEWAY_GRPC_HOST, TestConfig.GATEWAY_GRPC_PORT)
                .usePlaintext() // For testing only, use TLS in production
                .build();

        this.blockingStub = AtmServiceGrpc.newBlockingStub(channel)
                .withDeadlineAfter(TestConfig.GRPC_TIMEOUT_SECONDS, TimeUnit.SECONDS);
    }

    /**
     * Initialize ATM authentication session
     */
    public AuthInitResponse initAuth(String cardNumber, String expiry, String cvvHash, String atmId) {
        AuthInitRequest request = AuthInitRequest.newBuilder()
                .setCardNumber(cardNumber)
                .setExpiry(expiry)
                .setCvvHash(cvvHash)
                .setAtmId(atmId)
                .build();

        return blockingStub.initAuth(request);
    }

    /**
     * Get account balance
     */
    public BalanceResponse getBalance(String sessionToken, String encryptedPin) {
        BalanceRequest request = BalanceRequest.newBuilder()
                .setSessionToken(sessionToken)
                .setEncryptedPin(encryptedPin)
                .build();

        return blockingStub.getBalance(request);
    }

    /**
     * Withdraw cash
     */
    public WithdrawResponse withdraw(String sessionToken, double amount, String encryptedPin, String idempotencyKey) {
        Amount amountProto = Amount.newBuilder()
                .setValue(amount)
                .setCurrency("INR")
                .build();

        WithdrawRequest request = WithdrawRequest.newBuilder()
                .setSessionToken(sessionToken)
                .setAmount(amountProto)
                .setEncryptedPin(encryptedPin)
                .setIdempotencyKey(idempotencyKey)
                .build();

        return blockingStub.withdraw(request);
    }

    /**
     * Deposit cash
     */
    public DepositResponse deposit(String sessionToken, double amount, String encryptedPin, String idempotencyKey) {
        Amount amountProto = Amount.newBuilder()
                .setValue(amount)
                .setCurrency("INR")
                .build();

        DepositRequest request = DepositRequest.newBuilder()
                .setSessionToken(sessionToken)
                .setAmount(amountProto)
                .setEncryptedPin(encryptedPin)
                .setIdempotencyKey(idempotencyKey)
                .build();

        return blockingStub.deposit(request);
    }

    /**
     * Transfer funds
     */
    public TransferResponse transfer(String sessionToken, String recipientAccountNumber,
            String recipientIfsc, double amount, String remarks,
            String encryptedPin, String idempotencyKey) {
        Amount amountProto = Amount.newBuilder()
                .setValue(amount)
                .setCurrency("INR")
                .build();

        TransferRequest request = TransferRequest.newBuilder()
                .setSessionToken(sessionToken)
                .setRecipientAccountNumber(recipientAccountNumber)
                .setRecipientIfsc(recipientIfsc)
                .setAmount(amountProto)
                .setRemarks(remarks)
                .setEncryptedPin(encryptedPin)
                .setIdempotencyKey(idempotencyKey)
                .build();

        return blockingStub.transfer(request);
    }

    /**
     * Change PIN
     */
    public PinChangeResponse changePin(String sessionToken, String encryptedOldPin, String encryptedNewPin) {
        PinChangeRequest request = PinChangeRequest.newBuilder()
                .setSessionToken(sessionToken)
                .setEncryptedOldPin(encryptedOldPin)
                .setEncryptedNewPin(encryptedNewPin)
                .build();

        return blockingStub.changePin(request);
    }

    /**
     * End ATM session
     */
    public EndSessionResponse endSession(String sessionToken) {
        EndSessionRequest request = EndSessionRequest.newBuilder()
                .setSessionToken(sessionToken)
                .build();

        return blockingStub.endSession(request);
    }

    /**
     * Shutdown the gRPC channel
     */
    public void shutdown() throws InterruptedException {
        channel.shutdown().awaitTermination(5, TimeUnit.SECONDS);
    }
}
