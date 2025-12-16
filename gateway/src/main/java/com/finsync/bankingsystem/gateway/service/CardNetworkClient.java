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
    public InitAuthResponse processInitAuth(
            String cardNumber,
            String expiryDate,
            String cvvHash,
            String atmId,
            String acquiringBankId,
            String requestId) {

        log.info("Calling Card Network for InitAuth - RequestID: {}, ATM: {}, Card: ****{}",
                requestId, atmId, cardNumber.substring(Math.max(0, cardNumber.length() - 4)));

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

            log.info("Card Network InitAuth response - RequestID: {}, Success: {}, Code: {}",
                    requestId, response.getSuccess(), response.getResponseCode());

            return response;

        } catch (StatusRuntimeException e) {
            log.error("gRPC call failed to Card Network - RequestID: {}, Status: {}",
                    requestId, e.getStatus().getCode(), e);

            throw new CardNetworkException(
                    "Failed to contact Card Network: " + e.getStatus().getDescription(),
                    e);
        } catch (Exception e) {
            log.error("Unexpected error calling Card Network - RequestID: {}", requestId, e);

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
    public BalanceInquiryResponse processBalanceInquiry(
            String cardNumber,
            String encryptedPin,
            String atmId,
            String requestId) {

        log.info("Calling Card Network for Balance Inquiry - RequestID: {}, Card: ****{}, ATM: {}",
                requestId, cardNumber.substring(Math.max(0, cardNumber.length() - 4)), atmId);

        try {
            BalanceInquiryRequest request = BalanceInquiryRequest.newBuilder()
                    .setCardNumber(cardNumber)
                    .setEncryptedPin(encryptedPin)
                    .setAtmId(atmId)
                    .setRequestId(requestId)
                    .setTimestamp(System.currentTimeMillis())
                    .build();

            BalanceInquiryResponse response = cardNetworkStub.processBalanceInquiry(request);

            log.info("Card Network Balance Inquiry response - RequestID: {}, Success: {}, AvailableBalance: {}",
                    requestId, response.getSuccess(),
                    response.hasAvailableBalance() ? response.getAvailableBalance().getValue() : "N/A");

            return response;

        } catch (StatusRuntimeException e) {
            log.error("gRPC call failed to Card Network - RequestID: {}, Status: {}",
                    requestId, e.getStatus().getCode(), e);

            throw new CardNetworkException(
                    "Failed to contact Card Network: " + e.getStatus().getDescription(),
                    e);
        } catch (Exception e) {
            log.error("Unexpected error calling Card Network - RequestID: {}", requestId, e);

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
    public TransactionResponse processWithdrawal(
            String cardNumber,
            String encryptedPin,
            String atmId,
            double amount,
            String currency,
            String requestId) {

        log.info("Calling Card Network for Withdrawal - RequestID: {}, Card: ****{}, Amount: {}",
                requestId, cardNumber.substring(Math.max(0, cardNumber.length() - 4)), amount);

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

            log.info("Card Network Withdrawal response - RequestID: {}, Status: {}, TxnId: {}",
                    requestId, response.getStatus(), response.getTransactionId());

            return response;

        } catch (StatusRuntimeException e) {
            log.error("gRPC call failed to Card Network for Withdrawal - RequestID: {}, Status: {}",
                    requestId, e.getStatus().getCode(), e);
            throw new CardNetworkException("Failed to contact Card Network: " + e.getStatus().getDescription(), e);
        } catch (Exception e) {
            log.error("Unexpected error calling Card Network for Withdrawal - RequestID: {}", requestId, e);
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
    public TransactionResponse processDeposit(
            String cardNumber,
            String encryptedPin,
            String atmId,
            double amount,
            String currency,
            String requestId) {

        log.info("Calling Card Network for Deposit - RequestID: {}, Card: ****{}, Amount: {}",
                requestId, cardNumber.substring(Math.max(0, cardNumber.length() - 4)), amount);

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

            log.info("Card Network Deposit response - RequestID: {}, Status: {}, TxnId: {}",
                    requestId, response.getStatus(), response.getTransactionId());

            return response;

        } catch (StatusRuntimeException e) {
            log.error("gRPC call failed to Card Network for Deposit - RequestID: {}, Status: {}",
                    requestId, e.getStatus().getCode(), e);
            throw new CardNetworkException("Failed to contact Card Network: " + e.getStatus().getDescription(), e);
        } catch (Exception e) {
            log.error("Unexpected error calling Card Network for Deposit - RequestID: {}", requestId, e);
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
