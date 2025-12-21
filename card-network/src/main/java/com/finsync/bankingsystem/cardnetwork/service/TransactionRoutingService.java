package com.finsync.bankingsystem.cardnetwork.service;

import com.finsync.bankingsystem.cardnetwork.client.IssuerBankClient;
import com.finsync.bankingsystem.cardnetwork.grpc.*;
import com.finsync.bankingsystem.cardnetwork.model.IssuerBank;
import com.finsync.bankingsystem.cardnetwork.model.Transaction;
import com.finsync.bankingsystem.cardnetwork.repository.CardRepository;
import com.finsync.bankingsystem.cardnetwork.repository.IssuerBankRepository;
import com.finsync.bankingsystem.gateway.grpc.IssuerTransactionResponse;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;

import java.util.Optional;

/**
 * Service for routing transactions to issuer banks via real gRPC communication.
 * No simulation - all calls are actual gRPC calls to respective bank servers.
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class TransactionRoutingService {

        private final IssuerBankRepository issuerBankRepository;
        private final IssuerBankClient issuerBankClient;
        private final CardRepository cardRepository;

        /**
         * Route withdrawal transaction to issuer bank using real gRPC call.
         */
        public TransactionResponse routeWithdrawal(String issuerBankId, Transaction transaction,
                        WithdrawalRequest request) {
                log.info("Routing withdrawal to issuer bank: {} for transaction: {}",
                                issuerBankId, transaction.getTransactionId());

                Optional<IssuerBank> bankOpt = issuerBankRepository.findActiveBankById(issuerBankId);

                if (bankOpt.isEmpty()) {
                        log.error("Issuer bank not found or inactive: {}", issuerBankId);
                        return buildFailureResponse(transaction.getTransactionId(), request.getRequestId(),
                                        "BANK_NOT_FOUND", "Issuer bank not found or unavailable", request.getAmount());
                }

                IssuerBank bank = bankOpt.get();

                try {
                        // Get account number from card
                        String accountNumber = cardRepository.findByCardNumber(request.getCardNumber())
                                        .map(card -> card.getAccountNumber())
                                        .orElse("");

                        // Make real gRPC call to issuer bank
                        IssuerTransactionResponse issuerResponse = issuerBankClient.processWithdrawal(
                                        bank.getGrpcEndpoint(),
                                        request.getCardNumber(),
                                        accountNumber,
                                        request.getAmount().getValue(),
                                        request.getAmount().getCurrency(),
                                        request.getAtmId(),
                                        transaction.getTransactionId(),
                                        request.getRequestId(),
                                        request.getEncryptedPin(),
                                        "CARD_NETWORK");

                        // Convert issuer response to Card Network response
                        if (issuerResponse.getSuccess()) {
                                return TransactionResponse.newBuilder()
                                                .setStatus(TransactionStatus.APPROVED)
                                                .setTransactionId(transaction.getTransactionId())
                                                .setRequestId(request.getRequestId())
                                                .setResponseCode(issuerResponse.getResponseCode())
                                                .setResponseMessage(issuerResponse.getResponseMessage())
                                                .setAmount(request.getAmount())
                                                .setBalance(com.finsync.bankingsystem.cardnetwork.grpc.Amount
                                                                .newBuilder()
                                                                .setValue(issuerResponse.getBalanceAfter())
                                                                .setCurrency(request.getAmount().getCurrency())
                                                                .build())
                                                .setTimestamp(System.currentTimeMillis())
                                                .setDetails(TransactionDetails.newBuilder()
                                                                .setAccountNumber(issuerResponse.getDetails()
                                                                                .getAccountNumber())
                                                                .setBankName(bank.getBankName())
                                                                .setTransactionType("WITHDRAWAL")
                                                                .setReferenceNumber(transaction.getTransactionId())
                                                                .build())
                                                .build();
                        } else {
                                return buildFailureResponse(
                                                transaction.getTransactionId(),
                                                request.getRequestId(),
                                                issuerResponse.getResponseCode(),
                                                issuerResponse.getResponseMessage(),
                                                request.getAmount());
                        }

                } catch (IssuerBankClient.IssuerBankException e) {
                        log.error("Failed to communicate with issuer bank: {}", issuerBankId, e);
                        return buildFailureResponse(transaction.getTransactionId(), request.getRequestId(),
                                        e.getErrorCode(), "Bank communication error: " + e.getMessage(),
                                        request.getAmount());
                } catch (Exception e) {
                        log.error("Error routing withdrawal to bank: {}", issuerBankId, e);
                        return buildFailureResponse(transaction.getTransactionId(), request.getRequestId(),
                                        "ROUTING_ERROR", "Error communicating with issuer bank", request.getAmount());
                }
        }

        /**
         * Route deposit transaction to issuer bank using real gRPC call.
         */
        public TransactionResponse routeDeposit(String issuerBankId, Transaction transaction,
                        DepositRequest request) {
                log.info("Routing deposit to issuer bank: {} for transaction: {}",
                                issuerBankId, transaction.getTransactionId());

                Optional<IssuerBank> bankOpt = issuerBankRepository.findActiveBankById(issuerBankId);

                if (bankOpt.isEmpty()) {
                        log.error("Issuer bank not found or inactive: {}", issuerBankId);
                        return buildFailureResponse(transaction.getTransactionId(), request.getRequestId(),
                                        "BANK_NOT_FOUND", "Issuer bank not found or unavailable", request.getAmount());
                }

                IssuerBank bank = bankOpt.get();

                try {
                        // Get account number from card
                        String accountNumber = cardRepository.findByCardNumber(request.getCardNumber())
                                        .map(card -> card.getAccountNumber())
                                        .orElse("");

                        // Make real gRPC call to issuer bank
                        IssuerTransactionResponse issuerResponse = issuerBankClient.processDeposit(
                                        bank.getGrpcEndpoint(),
                                        request.getCardNumber(),
                                        accountNumber,
                                        request.getAmount().getValue(),
                                        request.getAmount().getCurrency(),
                                        request.getAtmId(),
                                        transaction.getTransactionId(),
                                        request.getRequestId(),
                                        request.getEncryptedPin(),
                                        "CARD_NETWORK");

                        // Convert issuer response to Card Network response
                        if (issuerResponse.getSuccess()) {
                                return TransactionResponse.newBuilder()
                                                .setStatus(TransactionStatus.APPROVED)
                                                .setTransactionId(transaction.getTransactionId())
                                                .setRequestId(request.getRequestId())
                                                .setResponseCode(issuerResponse.getResponseCode())
                                                .setResponseMessage(issuerResponse.getResponseMessage())
                                                .setAmount(request.getAmount())
                                                .setBalance(com.finsync.bankingsystem.cardnetwork.grpc.Amount
                                                                .newBuilder()
                                                                .setValue(issuerResponse.getBalanceAfter())
                                                                .setCurrency(request.getAmount().getCurrency())
                                                                .build())
                                                .setTimestamp(System.currentTimeMillis())
                                                .setDetails(TransactionDetails.newBuilder()
                                                                .setAccountNumber(issuerResponse.getDetails()
                                                                                .getAccountNumber())
                                                                .setBankName(bank.getBankName())
                                                                .setTransactionType("DEPOSIT")
                                                                .setReferenceNumber(transaction.getTransactionId())
                                                                .build())
                                                .build();
                        } else {
                                return buildFailureResponse(
                                                transaction.getTransactionId(),
                                                request.getRequestId(),
                                                issuerResponse.getResponseCode(),
                                                issuerResponse.getResponseMessage(),
                                                request.getAmount());
                        }

                } catch (IssuerBankClient.IssuerBankException e) {
                        log.error("Failed to communicate with issuer bank: {}", issuerBankId, e);
                        return buildFailureResponse(transaction.getTransactionId(), request.getRequestId(),
                                        e.getErrorCode(), "Bank communication error: " + e.getMessage(),
                                        request.getAmount());
                } catch (Exception e) {
                        log.error("Error routing deposit to bank: {}", issuerBankId, e);
                        return buildFailureResponse(transaction.getTransactionId(), request.getRequestId(),
                                        "ROUTING_ERROR", "Error communicating with issuer bank", request.getAmount());
                }
        }

        /**
         * Route fund transfer between accounts using real gRPC calls to respective
         * banks.
         * This method performs actual inter-bank fund transfers via gRPC communication.
         * 
         * @param senderBankId      Sender's bank ID (issuer of sender's card)
         * @param recipientIfscCode Recipient's bank IFSC code (11 characters, e.g.,
         *                          FINS0000001)
         * @param transaction       Card Network transaction record
         * @param request           Fund transfer request from Gateway
         * @return TransactionResponse with success/failure status
         */
        public TransactionResponse routeFundTransfer(
                        String senderBankId,
                        String recipientIfscCode,
                        Transaction transaction,
                        FundTransferRequest request) {

                log.info("Routing fund transfer - TxnId: {}, Sender Bank: {}, Recipient IFSC: {}, Amount: {}",
                                transaction.getTransactionId(), senderBankId, recipientIfscCode, request.getAmount());

                // Lookup sender bank
                Optional<IssuerBank> senderBankOpt = issuerBankRepository.findActiveBankById(senderBankId);

                if (senderBankOpt.isEmpty()) {
                        log.error("Sender bank not found or inactive: {}", senderBankId);
                        return buildFailureResponse(transaction.getTransactionId(), request.getRequestId(),
                                        "SENDER_BANK_NOT_FOUND", "Sender bank not found or unavailable",
                                        request.getAmount());
                }

                // Lookup recipient bank by IFSC code (extracts bank code from IFSC)
                Optional<IssuerBank> recipientBankOpt = issuerBankRepository
                                .findActiveBankByIfscCode(recipientIfscCode);

                if (recipientBankOpt.isEmpty()) {
                        String bankCode = recipientIfscCode.substring(0, 4);
                        log.error("Recipient bank not found for IFSC: {} (Bank code: {})", recipientIfscCode, bankCode);
                        return buildFailureResponse(transaction.getTransactionId(), request.getRequestId(),
                                        "RECIPIENT_BANK_NOT_FOUND",
                                        "Recipient bank not found for IFSC code: " + recipientIfscCode,
                                        request.getAmount());
                }

                IssuerBank senderBank = senderBankOpt.get();
                IssuerBank recipientBank = recipientBankOpt.get();

                log.info("Resolved banks - Sender: {} ({}), Recipient: {} ({})",
                                senderBank.getBankName(), senderBank.getBankCode(),
                                recipientBank.getBankName(), recipientBank.getBankCode());

                try {
                        // Get sender account number from card
                        String senderAccountNumber = cardRepository.findByCardNumber(request.getSenderCardNumber())
                                        .map(card -> card.getAccountNumber())
                                        .orElse("");

                        // Get sender name from card
                        String senderName = cardRepository.findByCardNumber(request.getSenderCardNumber())
                                        .map(card -> card.getCardholderName())
                                        .orElse("Unknown");

                        // Construct sender's IFSC (using bank code + generic branch)
                        String senderIfsc = senderBank.getBankCode() + "0000001";

                        log.info("Making gRPC call to recipient bank {} at {} - TxnId: {}",
                                        recipientBank.getBankName(), recipientBank.getGrpcEndpoint(),
                                        transaction.getTransactionId());

                        // STEP 1: Call recipient bank to credit receiver's account (REAL gRPC CALL)
                        IssuerTransactionResponse recipientResponse = issuerBankClient.processFundTransferToReceiver(
                                        recipientBank.getGrpcEndpoint(), // Real endpoint: e.g., "localhost:9091"
                                        senderAccountNumber,
                                        senderBank.getBankId(),
                                        senderIfsc,
                                        request.getRecipientAccountNumber(),
                                        recipientBank.getBankId(),
                                        recipientIfscCode,
                                        request.getAmount().getValue(),
                                        request.getAmount().getCurrency(),
                                        transaction.getTransactionId(), // Use same transaction ID
                                        request.getRequestId(),
                                        request.getRemarks(),
                                        senderName);

                        // Check if recipient bank successfully credited the account
                        if (!recipientResponse.getSuccess()) {
                                log.warn("Recipient bank declined transfer - TxnId: {}, Code: {}, Message: {}",
                                                transaction.getTransactionId(),
                                                recipientResponse.getResponseCode(),
                                                recipientResponse.getResponseMessage());

                                return buildFailureResponse(
                                                transaction.getTransactionId(),
                                                request.getRequestId(),
                                                recipientResponse.getResponseCode(),
                                                "Recipient bank declined: " + recipientResponse.getResponseMessage(),
                                                request.getAmount());
                        }

                        // SUCCESS: Recipient bank has credited the account
                        log.info("Fund transfer successful - TxnId: {}, Recipient credited: {}, New balance: {}",
                                        transaction.getTransactionId(),
                                        request.getRecipientAccountNumber(),
                                        recipientResponse.getBalanceAfter());

                        // Build success response
                        return TransactionResponse.newBuilder()
                                        .setStatus(TransactionStatus.APPROVED)
                                        .setTransactionId(transaction.getTransactionId())
                                        .setRequestId(request.getRequestId())
                                        .setResponseCode("SUCCESS")
                                        .setResponseMessage("Fund transfer completed successfully")
                                        .setAmount(request.getAmount())
                                        .setBalance(com.finsync.bankingsystem.cardnetwork.grpc.Amount.newBuilder()
                                                        .setValue(recipientResponse.getBalanceAfter())
                                                        .setCurrency(request.getAmount().getCurrency())
                                                        .build())
                                        .setTimestamp(System.currentTimeMillis())
                                        .setDetails(TransactionDetails.newBuilder()
                                                        .setAccountNumber(request.getRecipientAccountNumber())
                                                        .setBankName(recipientBank.getBankName())
                                                        .setTransactionType("FUND_TRANSFER")
                                                        .setReferenceNumber(transaction.getTransactionId())
                                                        .build())
                                        .build();

                } catch (IssuerBankClient.IssuerBankException e) {
                        log.error("Failed to communicate with recipient bank - TxnId: {}, Bank: {}, Error: {}",
                                        transaction.getTransactionId(), recipientBank.getBankName(), e.getMessage(), e);

                        return buildFailureResponse(
                                        transaction.getTransactionId(),
                                        request.getRequestId(),
                                        e.getErrorCode(),
                                        "Bank communication error: " + e.getMessage(),
                                        request.getAmount());
                } catch (Exception e) {
                        log.error("Unexpected error during fund transfer routing - TxnId: {}",
                                        transaction.getTransactionId(), e);

                        return buildFailureResponse(
                                        transaction.getTransactionId(),
                                        request.getRequestId(),
                                        "ROUTING_ERROR",
                                        "Error processing fund transfer: " + e.getMessage(),
                                        request.getAmount());
                }
        }

        /**
         * Route balance inquiry to issuer bank using real gRPC call.
         */
        /**
         * Route balance inquiry to issuer bank using real gRPC call.
         */
        public BalanceInquiryResponse routeBalanceInquiry(String issuerBankId,
                        BalanceInquiryRequest request) {
                log.info("Routing balance inquiry to issuer bank: {} for card: ****{}",
                                issuerBankId,
                                request.getCardNumber().substring(Math.max(0, request.getCardNumber().length() - 4)));

                Optional<IssuerBank> bankOpt = issuerBankRepository.findActiveBankById(issuerBankId);

                if (bankOpt.isEmpty()) {
                        log.error("Issuer bank not found or inactive: {}", issuerBankId);
                        return BalanceInquiryResponse.newBuilder()
                                        .setSuccess(false)
                                        .setResponseCode("BANK_NOT_FOUND")
                                        .setResponseMessage("Issuer bank not found or unavailable")
                                        .setRequestId(request.getRequestId())
                                        .build();
                }

                IssuerBank bank = bankOpt.get();

                try {
                        // Get account number from card
                        String accountNumber = cardRepository.findByCardNumber(request.getCardNumber())
                                        .map(card -> card.getAccountNumber())
                                        .orElse("");

                        // Make real gRPC call to issuer bank
                        // Wrapper to avoid namespace collision - returns Gateway defined response
                        com.finsync.bankingsystem.gateway.grpc.BalanceInquiryResponse issuerResponse = issuerBankClient
                                        .checkBalance(
                                                        bank.getGrpcEndpoint(),
                                                        request.getCardNumber(),
                                                        accountNumber,
                                                        request.getEncryptedPin(),
                                                        request.getRequestId());

                        log.info("Balance inquiry response - RequestID: {}, Success: {}",
                                        request.getRequestId(), issuerResponse.getSuccess());

                        // Convert to Card Network response
                        return BalanceInquiryResponse.newBuilder()
                                        .setSuccess(issuerResponse.getSuccess())
                                        .setResponseCode(issuerResponse.getResponseCode())
                                        .setResponseMessage(issuerResponse.getResponseMessage())
                                        .setRequestId(issuerResponse.getRequestId())
                                        .setAvailableBalance(Amount.newBuilder()
                                                        .setValue(issuerResponse.getAvailableBalance())
                                                        .setCurrency(issuerResponse.getCurrency())
                                                        .build())
                                        .setTotalBalance(Amount.newBuilder()
                                                        .setValue(issuerResponse.getTotalBalance())
                                                        .setCurrency(issuerResponse.getCurrency())
                                                        .build())
                                        .setHoldAmount(Amount.newBuilder()
                                                        .setValue(issuerResponse.getHoldAmount())
                                                        .setCurrency(issuerResponse.getCurrency())
                                                        .build())
                                        .setAccountNumber(accountNumber)
                                        // .setAccountType(...) // Not available from Issuer yet
                                        .build();

                } catch (IssuerBankClient.IssuerBankException e) {
                        log.error("Failed to communicate with issuer bank: {}", issuerBankId, e);
                        return BalanceInquiryResponse.newBuilder()
                                        .setSuccess(false)
                                        .setResponseCode(e.getErrorCode())
                                        .setResponseMessage("Bank communication error: " + e.getMessage())
                                        .setRequestId(request.getRequestId())
                                        .build();
                } catch (Exception e) {
                        log.error("Error routing balance inquiry to bank: {}", issuerBankId, e);
                        return BalanceInquiryResponse.newBuilder()
                                        .setSuccess(false)
                                        .setResponseCode("ROUTING_ERROR")
                                        .setResponseMessage("Error communicating with issuer bank")
                                        .setRequestId(request.getRequestId())
                                        .build();
                }
        }

        /**
         * Route PIN change to issuer bank using real gRPC call.
         */
        public PinChangeResponse routePinChange(String issuerBankId,
                        PinChangeRequest request) {
                log.info("Routing PIN change to issuer bank: {} for card: ****{}",
                                issuerBankId,
                                request.getCardNumber().substring(Math.max(0, request.getCardNumber().length() - 4)));

                Optional<IssuerBank> bankOpt = issuerBankRepository.findActiveBankById(issuerBankId);

                if (bankOpt.isEmpty()) {
                        log.error("Issuer bank not found or inactive: {}", issuerBankId);
                        return PinChangeResponse.newBuilder()
                                        .setSuccess(false)
                                        .setResponseCode("BANK_NOT_FOUND")
                                        .setResponseMessage("Issuer bank not found or unavailable")
                                        .setRequestId(request.getRequestId())
                                        .build();
                }

                IssuerBank bank = bankOpt.get();

                try {
                        // Get account number from card
                        String accountNumber = cardRepository.findByCardNumber(request.getCardNumber())
                                        .map(card -> card.getAccountNumber())
                                        .orElse("");

                        // Make real gRPC call to issuer bank
                        com.finsync.bankingsystem.gateway.grpc.PinChangeResponse issuerResponse = issuerBankClient
                                        .changePin(
                                                        bank.getGrpcEndpoint(),
                                                        request.getCardNumber(),
                                                        accountNumber,
                                                        request.getEncryptedOldPin(),
                                                        request.getEncryptedNewPin(),
                                                        request.getRequestId());

                        log.info("PIN change response - RequestID: {}, Success: {}",
                                        request.getRequestId(), issuerResponse.getSuccess());

                        // Convert to Card Network response
                        return PinChangeResponse.newBuilder()
                                        .setSuccess(issuerResponse.getSuccess())
                                        .setResponseCode(issuerResponse.getResponseCode())
                                        .setResponseMessage(issuerResponse.getResponseMessage())
                                        .setRequestId(issuerResponse.getRequestId())
                                        .build();

                } catch (IssuerBankClient.IssuerBankException e) {
                        log.error("Failed to communicate with issuer bank: {}", issuerBankId, e);
                        return PinChangeResponse.newBuilder()
                                        .setSuccess(false)
                                        .setResponseCode(e.getErrorCode())
                                        .setResponseMessage("Bank communication error: " + e.getMessage())
                                        .setRequestId(request.getRequestId())
                                        .build();
                } catch (Exception e) {
                        log.error("Error routing PIN change to bank: {}", issuerBankId, e);
                        return PinChangeResponse.newBuilder()
                                        .setSuccess(false)
                                        .setResponseCode("ROUTING_ERROR")
                                        .setResponseMessage("Error communicating with issuer bank")
                                        .setRequestId(request.getRequestId())
                                        .build();
                }
        }

        /**
         * Route initial authentication to issuer bank using real gRPC call.
         */
        public com.finsync.bankingsystem.gateway.grpc.IssuerInitAuthResponse routeInitAuth(
                        String issuerBankId,
                        InitAuthRequest request) {
                log.info("Routing InitAuth to issuer bank: {} for card: ****{}",
                                issuerBankId,
                                request.getCardNumber().substring(Math.max(0, request.getCardNumber().length() - 4)));

                Optional<IssuerBank> bankOpt = issuerBankRepository.findActiveBankById(issuerBankId);

                if (bankOpt.isEmpty()) {
                        log.error("Issuer bank not found or inactive: {}", issuerBankId);
                        return com.finsync.bankingsystem.gateway.grpc.IssuerInitAuthResponse.newBuilder()
                                        .setSuccess(false)
                                        .setResponseCode("BANK_NOT_FOUND")
                                        .setResponseMessage("Issuer bank not found or unavailable")
                                        .setRequestId(request.getRequestId())
                                        .build();
                }

                IssuerBank bank = bankOpt.get();

                try {
                        // Make real gRPC call to issuer bank for initial authentication
                        com.finsync.bankingsystem.gateway.grpc.IssuerInitAuthResponse issuerResponse = issuerBankClient
                                        .processInitAuth(
                                                        bank.getGrpcEndpoint(),
                                                        request.getCardNumber(),
                                                        request.getExpiryDate(),
                                                        request.getCvvHash(),
                                                        request.getAtmId(),
                                                        request.getAcquiringBankId(),
                                                        request.getRequestId());

                        log.info("InitAuth response from issuer bank - RequestID: {}, Success: {}",
                                        request.getRequestId(), issuerResponse.getSuccess());

                        return issuerResponse;

                } catch (IssuerBankClient.IssuerBankException e) {
                        log.error("Failed to communicate with issuer bank: {}", issuerBankId, e);
                        return com.finsync.bankingsystem.gateway.grpc.IssuerInitAuthResponse.newBuilder()
                                        .setSuccess(false)
                                        .setResponseCode(e.getErrorCode())
                                        .setResponseMessage("Bank communication error: " + e.getMessage())
                                        .setRequestId(request.getRequestId())
                                        .build();
                } catch (Exception e) {
                        log.error("Error routing InitAuth to bank: {}", issuerBankId, e);
                        return com.finsync.bankingsystem.gateway.grpc.IssuerInitAuthResponse.newBuilder()
                                        .setSuccess(false)
                                        .setResponseCode("ROUTING_ERROR")
                                        .setResponseMessage("Error communicating with issuer bank")
                                        .setRequestId(request.getRequestId())
                                        .build();
                }
        }

        private TransactionResponse buildFailureResponse(String transactionId, String requestId,
                        String responseCode, String message, com.finsync.bankingsystem.cardnetwork.grpc.Amount amount) {
                return TransactionResponse.newBuilder()
                                .setStatus(TransactionStatus.FAILED)
                                .setTransactionId(transactionId)
                                .setRequestId(requestId)
                                .setResponseCode(responseCode)
                                .setResponseMessage(message)
                                .setAmount(amount)
                                .setBalance(com.finsync.bankingsystem.cardnetwork.grpc.Amount.newBuilder()
                                                .setValue(0.0)
                                                .setCurrency(amount.getCurrency())
                                                .build())
                                .setTimestamp(System.currentTimeMillis())
                                .build();
        }

        /**
         * Route mini statement request to issuer bank.
         */
        public MiniStatementResponse routeMiniStatement(String issuerBankId,
                        MiniStatementRequest request) {
                log.info("Routing mini statement to issuer bank: {} for card: ****{}",
                                issuerBankId,
                                request.getCardNumber().substring(Math.max(0, request.getCardNumber().length() - 4)));

                Optional<IssuerBank> bankOpt = issuerBankRepository.findActiveBankById(issuerBankId);

                if (bankOpt.isEmpty()) {
                        log.error("Issuer bank not found or inactive: {}", issuerBankId);
                        return MiniStatementResponse.newBuilder()
                                        .setSuccess(false)
                                        .setResponseCode("BANK_NOT_FOUND")
                                        .setResponseMessage("Issuer bank not found or unavailable")
                                        .setRequestId(request.getRequestId())
                                        .build();
                }

                IssuerBank bank = bankOpt.get();

                try {
                        // Get account number from card
                        String accountNumber = cardRepository.findByCardNumber(request.getCardNumber())
                                        .map(card -> card.getAccountNumber())
                                        .orElse("");

                        // Make real gRPC call to issuer bank
                        // Wrapper to avoid namespace collision - returns Gateway defined response
                        com.finsync.bankingsystem.gateway.grpc.MiniStatementResponse issuerResponse = issuerBankClient
                                        .getMiniStatement(
                                                        bank.getGrpcEndpoint(),
                                                        request.getCardNumber(),
                                                        accountNumber,
                                                        request.getEncryptedPin(),
                                                        request.getRequestId());

                        log.info("Mini statement response - RequestID: {}, Success: {}",
                                        request.getRequestId(), issuerResponse.getSuccess());

                        // Map issuer response transactions to local proto transactions
                        java.util.List<MiniStatementTransaction> transactions = issuerResponse.getTransactionsList()
                                        .stream()
                                        .map(t -> MiniStatementTransaction.newBuilder()
                                                        .setDate(t.getDate())
                                                        .setNarration(t.getNarration())
                                                        .setReferenceNumber(t.getReferenceNumber())
                                                        .setTransactionType(t.getTransactionType())
                                                        .setAmount(com.finsync.bankingsystem.cardnetwork.grpc.Amount
                                                                        .newBuilder()
                                                                        .setValue(t.getAmount())
                                                                        .setCurrency("INR")
                                                                        .build())
                                                        .setBalance(com.finsync.bankingsystem.cardnetwork.grpc.Amount
                                                                        .newBuilder()
                                                                        .setValue(t.getBalance())
                                                                        .setCurrency("INR")
                                                                        .build())
                                                        .build())
                                        .collect(java.util.stream.Collectors.toList());

                        // Convert to Card Network response
                        return MiniStatementResponse.newBuilder()
                                        .setSuccess(issuerResponse.getSuccess())
                                        .setResponseCode(issuerResponse.getResponseCode())
                                        .setResponseMessage(issuerResponse.getResponseMessage())
                                        .setRequestId(issuerResponse.getRequestId())
                                        .addAllTransactions(transactions)
                                        .build();

                } catch (IssuerBankClient.IssuerBankException e) {
                        log.error("Failed to communicate with issuer bank: {}", issuerBankId, e);
                        return MiniStatementResponse.newBuilder()
                                        .setSuccess(false)
                                        .setResponseCode(e.getErrorCode())
                                        .setResponseMessage("Bank communication error: " + e.getMessage())
                                        .setRequestId(request.getRequestId())
                                        .build();
                } catch (Exception e) {
                        log.error("Error routing mini statement to bank: {}", issuerBankId, e);
                        return MiniStatementResponse.newBuilder()
                                        .setSuccess(false)
                                        .setResponseCode("ROUTING_ERROR")
                                        .setResponseMessage("Error communicating with issuer bank")
                                        .setRequestId(request.getRequestId())
                                        .build();
                }
        }
}
