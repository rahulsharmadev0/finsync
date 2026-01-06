package com.finsync.bankingsystem.gateway.feature.card;

import com.finsync.bankingsystem.cardnetwork.grpc.*;
import io.grpc.StatusRuntimeException;
import lombok.extern.slf4j.Slf4j;
import net.devh.boot.grpc.client.inject.GrpcClient;
import com.finsync.bankingsystem.gateway.core.util.Loggable;
import org.springframework.stereotype.Service;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.time.Instant;
import java.util.UUID;

/**
 * gRPC Client for Card Network System.
 * Provides methods to interact with the Card Network for card validation,
 * transaction processing, and routing operations.
 */
@Slf4j
@Service
public class CardNetworkClient {

    @GrpcClient("card-network")
    private CardNetworkServiceGrpc.CardNetworkServiceBlockingStub cardNetworkStub;

    /**
     * Validate card details through the Card Network.
     * 
     * @param cardNumber Card number
     * @param expiryDate Expiry date (MM/YY format)
     * @param cvv        CVV code
     * @param atmId      ATM identifier
     * @return CardValidationResponse from Card Network
     * @throws CardNetworkException if validation fails or network error occurs
     */
    @Loggable(maskedParams = { "cardNumber", "cvv" })
    public CardValidationResponse validateCard(String cardNumber, String expiryDate,
            String cvv, String atmId) {
        String requestId = generateRequestId();

        try {
            // Hash CVV before sending to card network for enhanced security
            String cvvHash = hashCvv(cvv);

            CardValidationRequest request = CardValidationRequest.newBuilder()
                    .setCardNumber(cardNumber)
                    .setExpiryDate(expiryDate)
                    .setCvvHash(cvvHash)
                    .setAtmId(atmId)
                    .setRequestId(requestId)
                    .setTimestamp(Instant.now().toEpochMilli())
                    .build();

            CardValidationResponse response = cardNetworkStub.validateCard(request);

            return response;

        } catch (StatusRuntimeException e) {
            throw new CardNetworkException("Card validation failed: " + e.getStatus().getDescription(), e);
        } catch (Exception e) {
            throw new CardNetworkException("Card validation error: " + e.getMessage(), e);
        }
    }

    /**
     * Process initial authentication via Card Network for external cards.
     * 
     * @param cardNumber      Card number
     * @param expiryDate      Card expiry (MM/YY format)
     * @param cvvHash         CVV hash
     * @param atmId           ATM ID
     * @param acquiringBankId Acquiring bank ID (this gateway's bank ID)
     * @param requestId       Request ID for tracking
     * @return InitAuthResponse from Card Network
     * @throws CardNetworkException if communication fails
     */
    @Loggable(maskedParams = { "cardNumber", "cvvHash" })
    public InitAuthResponse processInitAuth(
            String cardNumber,
            String expiryDate,
            String cvvHash,
            String atmId,
            String acquiringBankId,
            String requestId) {

        try {
            InitAuthRequest request = InitAuthRequest.newBuilder()
                    .setCardNumber(cardNumber)
                    .setExpiryDate(expiryDate)
                    .setCvvHash(cvvHash)
                    .setAtmId(atmId)
                    .setAcquiringBankId(acquiringBankId)
                    .setRequestId(requestId)
                    .setTimestamp(System.currentTimeMillis())
                    .build();

            InitAuthResponse response = cardNetworkStub.processInitAuth(request);

            return response;

        } catch (StatusRuntimeException e) {
            throw new CardNetworkException(
                    "Failed to contact Card Network: " + e.getStatus().getDescription(),
                    e);
        } catch (Exception e) {
            throw new CardNetworkException(
                    "Unexpected error contacting Card Network: " + e.getMessage(),
                    e);
        }
    }

    /**
     * Process balance inquiry through Card Network for external cards.
     * 
     * @param cardNumber   Card number
     * @param encryptedPin Encrypted PIN
     * @param atmId        ATM ID
     * @param requestId    Request ID for tracking
     * @return BalanceInquiryResponse from Card Network
     * @throws CardNetworkException if inquiry fails or network error occurs
     */
    @Loggable(maskedParams = { "cardNumber", "encryptedPin" })
    public BalanceInquiryResponse processBalanceInquiry(
            String cardNumber,
            String encryptedPin,
            String atmId,
            String requestId) {

        try {
            BalanceInquiryRequest request = BalanceInquiryRequest.newBuilder()
                    .setCardNumber(cardNumber)
                    .setEncryptedPin(encryptedPin)
                    .setAtmId(atmId)
                    .setRequestId(requestId)
                    .setTimestamp(System.currentTimeMillis())
                    .build();

            BalanceInquiryResponse response = cardNetworkStub.processBalanceInquiry(request);

            return response;

        } catch (StatusRuntimeException e) {
            throw new CardNetworkException(
                    "Failed to contact Card Network: " + e.getStatus().getDescription(),
                    e);
        } catch (Exception e) {
            throw new CardNetworkException(
                    "Unexpected error contacting Card Network: " + e.getMessage(),
                    e);
        }
    }

    /**
     * Process withdrawal through Card Network for external cards.
     * 
     * @param cardNumber   Card number
     * @param encryptedPin Encrypted PIN
     * @param atmId        ATM ID
     * @param amount       Amount to withdraw
     * @param currency     Currency code
     * @param requestId    Request ID for tracking
     * @return TransactionResponse from Card Network
     * @throws CardNetworkException if withdrawal fails or network error occurs
     */
    @Loggable(maskedParams = { "cardNumber", "encryptedPin" })
    public TransactionResponse processWithdrawal(
            String cardNumber,
            String encryptedPin,
            String atmId,
            double amount,
            String currency,
            String requestId) {

        try {
            WithdrawalRequest request = WithdrawalRequest.newBuilder()
                    .setCardNumber(cardNumber)
                    .setEncryptedPin(encryptedPin)
                    .setAtmId(atmId)
                    .setAmount(Amount.newBuilder().setValue(amount).setCurrency(currency).build())
                    .setRequestId(requestId)
                    .setTimestamp(System.currentTimeMillis())
                    .build();

            TransactionResponse response = cardNetworkStub.processWithdrawal(request);

            return response;

        } catch (StatusRuntimeException e) {
            throw new CardNetworkException("Failed to contact Card Network: " + e.getStatus().getDescription(), e);
        } catch (Exception e) {
            throw new CardNetworkException("Unexpected error contacting Card Network: " + e.getMessage(), e);
        }
    }

    /**
     * Process deposit through Card Network for external cards.
     * 
     * @param cardNumber   Card number
     * @param encryptedPin Encrypted PIN
     * @param atmId        ATM ID
     * @param amount       Amount to deposit
     * @param currency     Currency code
     * @param requestId    Request ID for tracking
     * @return TransactionResponse from Card Network
     * @throws CardNetworkException if deposit fails or network error occurs
     */
    @Loggable(maskedParams = { "cardNumber", "encryptedPin" })
    public TransactionResponse processDeposit(
            String cardNumber,
            String encryptedPin,
            String atmId,
            double amount,
            String currency,
            String requestId) {

        try {
            DepositRequest request = DepositRequest.newBuilder()
                    .setCardNumber(cardNumber)
                    .setEncryptedPin(encryptedPin)
                    .setAtmId(atmId)
                    .setAmount(Amount.newBuilder().setValue(amount).setCurrency(currency).build())
                    .setRequestId(requestId)
                    .setTimestamp(System.currentTimeMillis())
                    .build();

            TransactionResponse response = cardNetworkStub.processDeposit(request);

            return response;

        } catch (StatusRuntimeException e) {
            throw new CardNetworkException("Failed to contact Card Network: " + e.getStatus().getDescription(), e);
        } catch (Exception e) {
            throw new CardNetworkException("Unexpected error contacting Card Network: " + e.getMessage(), e);
        }
    }

    /**
     * Get transaction status from Card Network.
     * 
     * @param transactionId Transaction ID to query
     * @return TransactionStatusResponse from Card Network
     * @throws CardNetworkException if query fails or network error occurs
     */
    @Loggable
    public TransactionStatusResponse getTransactionStatus(String transactionId) {
        String requestId = generateRequestId();

        try {
            TransactionStatusRequest request = TransactionStatusRequest.newBuilder()
                    .setTransactionId(transactionId)
                    .setRequestId(requestId)
                    .build();

            TransactionStatusResponse response = cardNetworkStub.getTransactionStatus(request);

            return response;

        } catch (StatusRuntimeException e) {
            throw new CardNetworkException("Status query failed: " + e.getStatus().getDescription(), e);
        } catch (Exception e) {
            throw new CardNetworkException("Status query error: " + e.getMessage(), e);
        }
    }

    /**
     * Route transaction to issuer bank through Card Network.
     * 
     * @param cardNumber      Card number
     * @param transactionType Transaction type (WITHDRAWAL, DEPOSIT, TRANSFER)
     * @param payload         Transaction payload
     * @return RoutingResponse from Card Network
     * @throws CardNetworkException if routing fails or network error occurs
     */
    @Loggable(maskedParams = { "cardNumber" })
    public RoutingResponse routeToIssuerBank(String cardNumber, String transactionType,
            byte[] payload) {
        String requestId = generateRequestId();

        try {
            RoutingRequest request = RoutingRequest.newBuilder()
                    .setCardNumber(cardNumber)
                    .setTransactionType(transactionType)
                    .setPayload(com.google.protobuf.ByteString.copyFrom(payload))
                    .setRequestId(requestId)
                    .build();

            RoutingResponse response = cardNetworkStub.routeToIssuerBank(request);

            return response;

        } catch (StatusRuntimeException e) {
            throw new CardNetworkException("Routing failed: " + e.getStatus().getDescription(), e);
        } catch (Exception e) {
            throw new CardNetworkException("Routing error: " + e.getMessage(), e);
        }
    }

    /**
     * Get Mini Statement from Card Network for external cards.
     *
     * @param cardNumber   Card number
     * @param encryptedPin Encrypted PIN
     * @param atmId        ATM ID
     * @return MiniStatementResponse from Card Network
     */
    @Loggable(maskedParams = { "cardNumber", "encryptedPin" })
    public MiniStatementResponse getMiniStatement(
            String cardNumber,
            String encryptedPin,
            String atmId) {
        String requestId = generateRequestId();

        try {
            MiniStatementRequest request = MiniStatementRequest.newBuilder()
                    .setCardNumber(cardNumber)
                    .setEncryptedPin(encryptedPin)
                    .setAtmId(atmId)
                    .setRequestId(requestId)
                    .setTimestamp(System.currentTimeMillis())
                    .build();

            MiniStatementResponse response = cardNetworkStub.getMiniStatement(request);

            return response;

        } catch (StatusRuntimeException e) {
            throw new CardNetworkException("Mini statement failed: " + e.getStatus().getDescription(), e);
        } catch (Exception e) {
            throw new CardNetworkException("Mini statement error: " + e.getMessage(), e);
        }
    }

    /**
     * Generate unique request ID for tracking.
     */
    private String generateRequestId() {
        return "REQ-" + UUID.randomUUID().toString();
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
            log.error("SHA-256 algorithm not available", e);
            throw new CardNetworkException("CVV hashing failed: " + e.getMessage(), e);
        }
    }

    /**
     * Process fund transfer through Card Network.
     * 
     * @param senderCardNumber       Sender's card number
     * @param encryptedPin           Encrypted PIN
     * @param recipientAccountNumber Recipient's account number
     * @param recipientBankIfsc      Recipient's bank IFSC code
     * @param amount                 Amount to transfer
     * @param atmId                  ATM ID
     * @param remarks                Transaction remarks
     * @param transactionId          Transaction ID
     * @return TransactionResponse from Card Network
     * @throws CardNetworkException if transfer fails or network error occurs
     */
    @Loggable(maskedParams = { "senderCardNumber", "encryptedPin" })
    public TransactionResponse processFundTransfer(
            String senderCardNumber,
            String encryptedPin,
            String recipientAccountNumber,
            String recipientBankIfsc,
            double amount,
            String atmId,
            String remarks,
            String transactionId) {

        String requestId = generateRequestId();

        try {
            FundTransferRequest request = FundTransferRequest.newBuilder()
                    .setSenderCardNumber(senderCardNumber)
                    .setEncryptedPin(encryptedPin)
                    .setRecipientAccountNumber(recipientAccountNumber)
                    .setRecipientBankIfsc(recipientBankIfsc)
                    .setAmount(Amount.newBuilder().setValue(amount).setCurrency("INR").build())
                    .setAtmId(atmId)
                    .setRequestId(requestId)
                    .setTimestamp(System.currentTimeMillis())
                    .setRemarks(remarks)
                    .setTransactionId(transactionId)
                    .build();

            TransactionResponse response = cardNetworkStub.processFundTransfer(request);

            return response;

        } catch (StatusRuntimeException e) {
            throw new CardNetworkException("Fund transfer failed: " + e.getStatus().getDescription(), e);
        } catch (Exception e) {
            throw new CardNetworkException("Fund transfer error: " + e.getMessage(), e);
        }
    }

    /**
     * Custom exception for Card Network errors.
     */
    public static class CardNetworkException extends RuntimeException {
        public CardNetworkException(String message) {
            super(message);
        }

        public CardNetworkException(String message, Throwable cause) {
            super(message, cause);
        }
    }
}
