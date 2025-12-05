package com.finsync.bankingsystem.gateway.service;

import com.finsync.bankingsystem.cardnetwork.grpc.*;
import io.grpc.StatusRuntimeException;
import lombok.extern.slf4j.Slf4j;
import net.devh.boot.grpc.client.inject.GrpcClient;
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
    public CardValidationResponse validateCard(String cardNumber, String expiryDate,
            String cvv, String atmId) {
        String requestId = generateRequestId();

        log.info("Validating card through Card Network - RequestId: {}, ATM: {}, Card: ****{}",
                requestId, atmId, cardNumber.substring(Math.max(0, cardNumber.length() - 4)));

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

            log.info("Card validation response - RequestId: {}, Valid: {}, Code: {}",
                    requestId, response.getIsValid(), response.getResponseCode());

            return response;

        } catch (StatusRuntimeException e) {
            log.error("Card Network validation failed - RequestId: {}, Error: {}",
                    requestId, e.getMessage(), e);
            throw new CardNetworkException("Card validation failed: " + e.getStatus().getDescription(), e);
        } catch (Exception e) {
            log.error("Unexpected error during card validation - RequestId: {}", requestId, e);
            throw new CardNetworkException("Card validation error: " + e.getMessage(), e);
        }
    }

    /**
     * Process withdrawal transaction through Card Network.
     * 
     * @param cardNumber   Card number
     * @param encryptedPin Encrypted PIN
     * @param amount       Withdrawal amount
     * @param atmId        ATM identifier
     * @param currency     Currency code (e.g., USD, EUR)
     * @return TransactionResponse from Card Network
     * @throws CardNetworkException if transaction fails or network error occurs
     */
    public TransactionResponse processWithdrawal(String cardNumber, String encryptedPin,
            double amount, String atmId, String currency) {
        String requestId = generateRequestId();

        log.info("Processing withdrawal through Card Network - RequestId: {}, ATM: {}, Amount: {}",
                requestId, atmId, amount);

        try {
            WithdrawalRequest request = WithdrawalRequest.newBuilder()
                    .setCardNumber(cardNumber)
                    .setEncryptedPin(encryptedPin)
                    .setAmount(Amount.newBuilder()
                            .setValue(amount)
                            .setCurrency(currency)
                            .build())
                    .setAtmId(atmId)

                    .setRequestId(requestId)
                    .setTimestamp(Instant.now().toEpochMilli())
                    .build();

            TransactionResponse response = cardNetworkStub.processWithdrawal(request);

            log.info("Withdrawal response - RequestId: {}, Success: {}, TxnId: {}, Code: {}",
                    requestId, response.getStatus() == TransactionStatus.APPROVED, response.getTransactionId(),
                    response.getResponseCode());

            return response;

        } catch (StatusRuntimeException e) {
            log.error("Card Network withdrawal failed - RequestId: {}, Error: {}",
                    requestId, e.getMessage(), e);
            throw new CardNetworkException("Withdrawal processing failed: " + e.getStatus().getDescription(), e);
        } catch (Exception e) {
            log.error("Unexpected error during withdrawal - RequestId: {}", requestId, e);
            throw new CardNetworkException("Withdrawal error: " + e.getMessage(), e);
        }
    }

    /**
     * Process deposit transaction through Card Network.
     * 
     * @param transactionId Pre-generated transaction ID from initiating bank
     * @param cardNumber    Card number
     * @param encryptedPin  Encrypted PIN
     * @param amount        Deposit amount
     * @param atmId         ATM identifier
     * @param currency      Currency code
     * @return TransactionResponse from Card Network
     * @throws CardNetworkException if transaction fails or network error occurs
     */
    public TransactionResponse processDeposit(String transactionId, String cardNumber, String encryptedPin,
            double amount, String atmId, String currency) {
        String requestId = generateRequestId();

        log.info("Processing deposit through Card Network - RequestId: {}, ATM: {}, Amount: {}",
                requestId, atmId, amount);

        try {
            DepositRequest request = DepositRequest.newBuilder()
                    .setTransactionId(transactionId)
                    .setCardNumber(cardNumber)
                    .setEncryptedPin(encryptedPin)
                    .setAmount(Amount.newBuilder()
                            .setValue(amount)
                            .setCurrency(currency)
                            .build())
                    .setAtmId(atmId)

                    .setRequestId(requestId)
                    .setTimestamp(Instant.now().toEpochMilli())
                    .build();

            TransactionResponse response = cardNetworkStub.processDeposit(request);

            log.info("Deposit response - RequestId: {}, Success: {}, TxnId: {}, Code: {}",
                    requestId, response.getStatus() == TransactionStatus.APPROVED, response.getTransactionId(),
                    response.getResponseCode());

            return response;

        } catch (StatusRuntimeException e) {
            log.error("Card Network deposit failed - RequestId: {}, Error: {}",
                    requestId, e.getMessage(), e);
            throw new CardNetworkException("Deposit processing failed: " + e.getStatus().getDescription(), e);
        } catch (Exception e) {
            log.error("Unexpected error during deposit - RequestId: {}", requestId, e);
            throw new CardNetworkException("Deposit error: " + e.getMessage(), e);
        }
    }

    /**
     * Process fund transfer through Card Network.
     * 
     * @param senderCardNumber       Sender's card number
     * @param encryptedPin           Encrypted PIN
     * @param recipientAccountNumber Recipient account number
     * @param recipientBankIfsc      Recipient bank IFSC code (11 characters:
     *                               AAAA0BBBBBB)
     * @param amount                 Transfer amount
     * @param currency               Currency code
     * @param atmId                  ATM identifier
     * @param remarks                Transfer remarks/description
     * @return TransactionResponse from Card Network
     * @throws CardNetworkException if transaction fails or network error occurs
     */
    /**
     * Process fund transfer between accounts through Card Network.
     * 
     * @param transactionId          Pre-generated transaction ID from initiating
     *                               bank
     * @param senderCardNumber       Sender's card number
     * @param encryptedPin           Encrypted PIN for validation
     * @param recipientAccountNumber Recipient's account number
     * @param recipientBankIfsc      Recipient's bank IFSC code
     * @param amount                 Transfer amount
     * @param currency               Currency code
     * @param atmId                  ATM identifier
     * @param remarks                Transaction remarks
     * @return TransactionResponse from Card Network
     * @throws CardNetworkException if transfer fails or network error occurs
     */
    public TransactionResponse processFundTransfer(String transactionId, String senderCardNumber, String encryptedPin,
            String recipientAccountNumber, String recipientBankIfsc,
            double amount, String currency, String atmId,
            String remarks) {
        String requestId = generateRequestId();

        log.info(
                "Processing fund transfer through Card Network - TxnId: {}, RequestId: {}, ATM: {}, Amount: {}, IFSC: {}",
                transactionId, requestId, atmId, amount, recipientBankIfsc);

        try {
            FundTransferRequest request = FundTransferRequest.newBuilder()
                    .setTransactionId(transactionId) // Pass our transaction ID to Card Network
                    .setSenderCardNumber(senderCardNumber)
                    .setEncryptedPin(encryptedPin)
                    .setRecipientAccountNumber(recipientAccountNumber)
                    .setRecipientBankIfsc(recipientBankIfsc)
                    .setAmount(Amount.newBuilder()
                            .setValue(amount)
                            .setCurrency(currency)
                            .build())

                    .setAtmId(atmId)
                    .setRequestId(requestId)
                    .setTimestamp(Instant.now().toEpochMilli())
                    .setRemarks(remarks != null ? remarks : "ATM Fund Transfer")
                    .build();

            TransactionResponse response = cardNetworkStub.processFundTransfer(request);

            log.info("Fund transfer response - TxnId: {}, RequestId: {}, Success: {}, NetworkTxnId: {}, Code: {}",
                    transactionId, requestId, response.getStatus() == TransactionStatus.APPROVED,
                    response.getTransactionId(),
                    response.getResponseCode());

            return response;

        } catch (StatusRuntimeException e) {
            log.error("Card Network fund transfer failed - TxnId: {}, RequestId: {}, Error: {}",
                    transactionId, requestId, e.getMessage(), e);
            throw new CardNetworkException("Fund transfer failed: " + e.getStatus().getDescription(), e);
        } catch (Exception e) {
            log.error("Unexpected error during fund transfer - TxnId: {}, RequestId: {}",
                    transactionId, requestId, e);
            throw new CardNetworkException("Fund transfer error: " + e.getMessage(), e);
        }
    }

    /**
     * Get transaction status from Card Network.
     * 
     * @param transactionId Transaction ID to query
     * @return TransactionStatusResponse from Card Network
     * @throws CardNetworkException if query fails or network error occurs
     */
    public TransactionStatusResponse getTransactionStatus(String transactionId) {
        String requestId = generateRequestId();

        log.info("Querying transaction status - RequestId: {}, TxnId: {}", requestId, transactionId);

        try {
            TransactionStatusRequest request = TransactionStatusRequest.newBuilder()
                    .setTransactionId(transactionId)
                    .setRequestId(requestId)
                    .build();

            TransactionStatusResponse response = cardNetworkStub.getTransactionStatus(request);

            log.info("Transaction status response - RequestId: {}, TxnId: {}, Status: {}",
                    requestId, transactionId, response.getStatus());

            return response;

        } catch (StatusRuntimeException e) {
            log.error("Card Network status query failed - RequestId: {}, TxnId: {}, Error: {}",
                    requestId, transactionId, e.getMessage(), e);
            throw new CardNetworkException("Status query failed: " + e.getStatus().getDescription(), e);
        } catch (Exception e) {
            log.error("Unexpected error during status query - RequestId: {}, TxnId: {}",
                    requestId, transactionId, e);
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
    public RoutingResponse routeToIssuerBank(String cardNumber, String transactionType,
            byte[] payload) {
        String requestId = generateRequestId();

        log.info("Routing to issuer bank - RequestId: {}, Type: {}", requestId, transactionType);

        try {
            RoutingRequest request = RoutingRequest.newBuilder()
                    .setCardNumber(cardNumber)
                    .setTransactionType(transactionType)
                    .setPayload(com.google.protobuf.ByteString.copyFrom(payload))
                    .setRequestId(requestId)
                    .build();

            RoutingResponse response = cardNetworkStub.routeToIssuerBank(request);

            log.info("Routing response - RequestId: {}, Routed: {}, BankId: {}",
                    requestId, response.getRouted(), response.getIssuerBankId());

            return response;

        } catch (StatusRuntimeException e) {
            log.error("Card Network routing failed - RequestId: {}, Error: {}",
                    requestId, e.getMessage(), e);
            throw new CardNetworkException("Routing failed: " + e.getStatus().getDescription(), e);
        } catch (Exception e) {
            log.error("Unexpected error during routing - RequestId: {}", requestId, e);
            throw new CardNetworkException("Routing error: " + e.getMessage(), e);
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
