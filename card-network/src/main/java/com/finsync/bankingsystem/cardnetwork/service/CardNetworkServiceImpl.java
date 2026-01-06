package com.finsync.bankingsystem.cardnetwork.service;

import com.finsync.bankingsystem.cardnetwork.grpc.*;
import com.finsync.bankingsystem.cardnetwork.model.Card;
import com.finsync.bankingsystem.cardnetwork.model.IssuerBank;
import com.finsync.bankingsystem.cardnetwork.model.Transaction;
import com.finsync.bankingsystem.cardnetwork.model.TransactionType;
import com.finsync.bankingsystem.cardnetwork.repository.CardRepository;
import com.finsync.bankingsystem.cardnetwork.repository.IssuerBankRepository;
import com.finsync.bankingsystem.cardnetwork.repository.TransactionRepository;
import io.grpc.stub.StreamObserver;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import net.devh.boot.grpc.server.service.GrpcService;
import org.springframework.cache.annotation.Cacheable;

import java.time.LocalDateTime;
import java.util.Optional;
import java.util.UUID;

/**
 * gRPC Service Implementation for Card Network
 * Handles all card-related operations and transaction routing
 */
@Slf4j
@GrpcService
@RequiredArgsConstructor
public class CardNetworkServiceImpl extends CardNetworkServiceGrpc.CardNetworkServiceImplBase {

        private final CardRepository cardRepository;
        private final TransactionRepository transactionRepository;
        private final IssuerBankRepository issuerBankRepository;
        private final CardValidationService cardValidationService;
        private final TransactionRoutingService transactionRoutingService;

        @Override
        public void validateCard(CardValidationRequest request,
                        StreamObserver<CardValidationResponse> responseObserver) {
                log.info("Validating card - RequestID: {}, ATM: {}", request.getRequestId(), request.getAtmId());

                try {
                        CardValidationResponse response = cardValidationService.validateCard(
                                        request.getCardNumber(),
                                        request.getExpiryDate(),
                                        request.getCvvHash(),
                                        request.getAtmId(),
                                        request.getRequestId());

                        responseObserver.onNext(response);
                        responseObserver.onCompleted();

                        log.info("Card validation completed - RequestID: {}, Valid: {}",
                                        request.getRequestId(), response.getIsValid());
                } catch (Exception e) {
                        log.error("Error validating card - RequestID: {}", request.getRequestId(), e);
                        responseObserver.onError(e);
                }
        }

        @Override
        public void getMiniStatement(MiniStatementRequest request,
                        StreamObserver<MiniStatementResponse> responseObserver) {
                log.info("Processing Mini Statement - RequestID: {}, Card: ****{}",
                                request.getRequestId(),
                                request.getCardNumber().substring(Math.max(0, request.getCardNumber().length() - 4)));

                try {
                        // Get card details
                        Optional<Card> cardOpt = cardRepository.findActiveCardByCardNumber(request.getCardNumber());

                        if (cardOpt.isEmpty()) {
                                MiniStatementResponse response = MiniStatementResponse
                                                .newBuilder()
                                                .setSuccess(false)
                                                .setResponseCode("CARD_NOT_FOUND")
                                                .setResponseMessage("Card not found or inactive")
                                                .setRequestId(request.getRequestId())
                                                .build();

                                responseObserver.onNext(response);
                                responseObserver.onCompleted();
                                return;
                        }

                        Card card = cardOpt.get();

                        // Route to issuer bank for mini statement
                        MiniStatementResponse response = transactionRoutingService
                                        .routeMiniStatement(
                                                        card.getIssuerBankId(),
                                                        request);

                        responseObserver.onNext(response);
                        responseObserver.onCompleted();

                        log.info("Mini Statement processed - RequestID: {}, Success: {}",
                                        request.getRequestId(), response.getSuccess());

                } catch (Exception e) {
                        log.error("Error processing Mini Statement - RequestID: {}", request.getRequestId(), e);
                        responseObserver.onError(e);
                }
        }

        @Override
        public void processWithdrawal(WithdrawalRequest request, StreamObserver<TransactionResponse> responseObserver) {
                log.info("Processing withdrawal - RequestID: {}, TxnID: {}, Amount: {}",
                                request.getRequestId(), request.getTransactionId(), request.getAmount());

                try {
                        // Create transaction record using Gateway's transaction ID (if provided)
                        String transactionId = (request.getTransactionId() != null
                                        && !request.getTransactionId().isEmpty())
                                                        ? request.getTransactionId()
                                                        : UUID.randomUUID().toString();

                        Transaction transaction = Transaction.builder()
                                        .transactionId(transactionId)
                                        .requestId(request.getRequestId())
                                        .cardNumber(request.getCardNumber())
                                        .transactionType(TransactionType.WITHDRAWAL)
                                        .amount(request.getAmount().getValue())
                                        .currency(request.getAmount().getCurrency())
                                        .atmId(request.getAtmId())
                                        .status(com.finsync.bankingsystem.cardnetwork.model.TransactionStatus.PENDING)
                                        .createdAt(LocalDateTime.now())
                                        .build();

                        transaction = transactionRepository.save(transaction);
                        transaction.markNotNew(); // Mark as existing to ensure subsequent saves are UDPATEs

                        // Get card details and route to issuer bank
                        Optional<Card> cardOpt = cardRepository.findActiveCardByCardNumber(request.getCardNumber());

                        if (cardOpt.isEmpty()) {
                                TransactionResponse response = buildFailureResponse(
                                                transaction.getTransactionId(),
                                                request.getRequestId(),
                                                "CARD_NOT_FOUND",
                                                "Card not found or inactive",
                                                request.getAmount());

                                updateTransactionStatus(transaction,
                                                com.finsync.bankingsystem.cardnetwork.model.TransactionStatus.FAILED,
                                                "CARD_NOT_FOUND");
                                responseObserver.onNext(response);
                                responseObserver.onCompleted();
                                return;
                        }

                        Card card = cardOpt.get();
                        transaction.setIssuerBankId(card.getIssuerBankId());
                        transactionRepository.save(transaction);

                        // Route to issuer bank
                        TransactionResponse response = transactionRoutingService.routeWithdrawal(
                                        card.getIssuerBankId(),
                                        transaction,
                                        request);

                        // Update transaction status
                        // Update transaction status
                        com.finsync.bankingsystem.cardnetwork.model.TransactionStatus status = (response
                                        .getStatus() == TransactionStatus.APPROVED)
                                                        ? com.finsync.bankingsystem.cardnetwork.model.TransactionStatus.SUCCESS
                                                        : com.finsync.bankingsystem.cardnetwork.model.TransactionStatus.FAILED;
                        updateTransactionStatus(transaction, status, response.getResponseCode());

                        responseObserver.onNext(response);
                        responseObserver.onCompleted();

                        log.info("Withdrawal processed - RequestID: {}, Status: {}",
                                        request.getRequestId(), status);

                } catch (Exception e) {
                        log.error("Error processing withdrawal - RequestID: {}", request.getRequestId(), e);
                        responseObserver.onError(e);
                }
        }

        @Override
        public void processDeposit(DepositRequest request, StreamObserver<TransactionResponse> responseObserver) {
                log.info("Processing deposit - RequestID: {}, TxnID: {}, Amount: {}",
                                request.getRequestId(), request.getTransactionId(), request.getAmount());

                try {
                        // Create transaction record using Gateway's transaction ID
                        String transactionId = (request.getTransactionId() != null
                                        && !request.getTransactionId().isEmpty())
                                                        ? request.getTransactionId()
                                                        : UUID.randomUUID().toString();

                        Transaction transaction = Transaction.builder()
                                        .transactionId(transactionId)
                                        .requestId(request.getRequestId())
                                        .cardNumber(request.getCardNumber())
                                        .transactionType(TransactionType.DEPOSIT)
                                        .amount(request.getAmount().getValue())
                                        .currency(request.getAmount().getCurrency())
                                        .atmId(request.getAtmId())
                                        .status(com.finsync.bankingsystem.cardnetwork.model.TransactionStatus.PENDING)
                                        .createdAt(LocalDateTime.now())
                                        .build();

                        transaction = transactionRepository.save(transaction);
                        transaction.markNotNew(); // Mark as existing to ensure subsequent saves are UDPATEs

                        // Get card details and route to issuer bank
                        Optional<Card> cardOpt = cardRepository.findActiveCardByCardNumber(request.getCardNumber());

                        if (cardOpt.isEmpty()) {
                                TransactionResponse response = buildFailureResponse(
                                                transaction.getTransactionId(),
                                                request.getRequestId(),
                                                "CARD_NOT_FOUND",
                                                "Card not found or inactive",
                                                request.getAmount());

                                updateTransactionStatus(transaction,
                                                com.finsync.bankingsystem.cardnetwork.model.TransactionStatus.FAILED,
                                                "CARD_NOT_FOUND");
                                responseObserver.onNext(response);
                                responseObserver.onCompleted();
                                return;
                        }

                        Card card = cardOpt.get();
                        transaction.setIssuerBankId(card.getIssuerBankId());
                        transactionRepository.save(transaction);

                        // Route to issuer bank
                        TransactionResponse response = transactionRoutingService.routeDeposit(
                                        card.getIssuerBankId(),
                                        transaction,
                                        request);

                        // Update transaction status
                        // Update transaction status
                        com.finsync.bankingsystem.cardnetwork.model.TransactionStatus status = (response
                                        .getStatus() == TransactionStatus.APPROVED)
                                                        ? com.finsync.bankingsystem.cardnetwork.model.TransactionStatus.SUCCESS
                                                        : com.finsync.bankingsystem.cardnetwork.model.TransactionStatus.FAILED;
                        updateTransactionStatus(transaction, status, response.getResponseCode());

                        responseObserver.onNext(response);
                        responseObserver.onCompleted();

                        log.info("Deposit processed - RequestID: {}, Status: {}",
                                        request.getRequestId(), status);

                } catch (Exception e) {
                        log.error("Error processing deposit - RequestID: {}", request.getRequestId(), e);
                        responseObserver.onError(e);
                }
        }

        @Override
        public void processFundTransfer(FundTransferRequest request,
                        StreamObserver<TransactionResponse> responseObserver) {
                log.info("Processing fund transfer - RequestID: {}, TxnID: {}, Amount: {}",
                                request.getRequestId(), request.getTransactionId(), request.getAmount());

                try {
                        // Create transaction record using Gateway's transaction ID
                        Transaction transaction = Transaction.builder()
                                        .transactionId(request.getTransactionId()) // ✅ Use Gateway's transaction ID
                                        .requestId(request.getRequestId())
                                        .cardNumber(request.getSenderCardNumber())
                                        .transactionType(TransactionType.FUND_TRANSFER)
                                        .amount(request.getAmount().getValue())
                                        .currency(request.getAmount().getCurrency())
                                        .atmId(request.getAtmId())
                                        .recipientBankId(request.getRecipientBankIfsc()) // Store IFSC code
                                        .recipientAccountNumber(request.getRecipientAccountNumber())
                                        .remarks(request.getRemarks())
                                        .status(com.finsync.bankingsystem.cardnetwork.model.TransactionStatus.PENDING)
                                        .createdAt(LocalDateTime.now())
                                        .build();

                        transaction = transactionRepository.save(transaction);
                        transaction.markNotNew(); // Mark as existing to ensure subsequent saves are UDPATEs

                        // Get sender card details
                        Optional<Card> cardOpt = cardRepository
                                        .findActiveCardByCardNumber(request.getSenderCardNumber());

                        if (cardOpt.isEmpty()) {
                                TransactionResponse response = buildFailureResponse(
                                                transaction.getTransactionId(),
                                                request.getRequestId(),
                                                "CARD_NOT_FOUND",
                                                "Sender card not found or inactive",
                                                request.getAmount());

                                updateTransactionStatus(transaction,
                                                com.finsync.bankingsystem.cardnetwork.model.TransactionStatus.FAILED,
                                                "CARD_NOT_FOUND");
                                responseObserver.onNext(response);
                                responseObserver.onCompleted();
                                return;
                        }

                        Card card = cardOpt.get();
                        transaction.setIssuerBankId(card.getIssuerBankId());
                        transactionRepository.save(transaction);

                        // Route fund transfer using IFSC code
                        TransactionResponse response = transactionRoutingService.routeFundTransfer(
                                        card.getIssuerBankId(),
                                        request.getRecipientBankIfsc(), // Pass IFSC code, not bank ID
                                        transaction,
                                        request);

                        // Update transaction status
                        // Update transaction status
                        com.finsync.bankingsystem.cardnetwork.model.TransactionStatus status = (response
                                        .getStatus() == TransactionStatus.APPROVED)
                                                        ? com.finsync.bankingsystem.cardnetwork.model.TransactionStatus.SUCCESS
                                                        : com.finsync.bankingsystem.cardnetwork.model.TransactionStatus.FAILED;
                        updateTransactionStatus(transaction, status, response.getResponseCode());

                        responseObserver.onNext(response);
                        responseObserver.onCompleted();

                        log.info("Fund transfer processed - RequestID: {}, TxnID: {}, Status: {}",
                                        request.getRequestId(), transaction.getTransactionId(), status);

                } catch (Exception e) {
                        log.error("Error processing fund transfer - RequestID: {}", request.getRequestId(), e);
                        responseObserver.onError(e);
                }
        }

        @Override
        public void getTransactionStatus(TransactionStatusRequest request,
                        StreamObserver<TransactionStatusResponse> responseObserver) {
                log.info("Getting transaction status - TransactionID: {}", request.getTransactionId());

                try {
                        Optional<Transaction> transactionOpt = transactionRepository
                                        .findByTransactionId(request.getTransactionId());

                        if (transactionOpt.isEmpty()) {
                                TransactionStatusResponse response = TransactionStatusResponse.newBuilder()
                                                .setTransactionId(request.getTransactionId())
                                                .setStatus(TransactionStatus.FAILED)
                                                .setResponseMessage("Transaction not found")
                                                .setTimestamp(System.currentTimeMillis())
                                                .build();

                                responseObserver.onNext(response);
                                responseObserver.onCompleted();
                                return;
                        }

                        Transaction transaction = transactionOpt.get();

                        TransactionStatus protoStatus;
                        switch (transaction.getStatus()) {
                                case SUCCESS:
                                        protoStatus = TransactionStatus.APPROVED;
                                        break;
                                case PENDING:
                                        protoStatus = TransactionStatus.PENDING;
                                        break;
                                case FAILED:
                                        protoStatus = TransactionStatus.FAILED;
                                        break;
                                case DECLINED:
                                        protoStatus = TransactionStatus.DECLINED;
                                        break;
                                case REVERSED:
                                        protoStatus = TransactionStatus.REVERSED;
                                        break;
                                default:
                                        protoStatus = TransactionStatus.FAILED;
                        }

                        TransactionStatusResponse response = TransactionStatusResponse.newBuilder()
                                        .setTransactionId(transaction.getTransactionId())
                                        .setStatus(protoStatus)
                                        .setResponseMessage(
                                                        transaction.getResponseMessage() != null
                                                                        ? transaction.getResponseMessage()
                                                                        : "")
                                        .setTimestamp(System.currentTimeMillis())
                                        .setDetails(TransactionDetails.newBuilder()
                                                        .setTransactionType(transaction.getTransactionType().name())
                                                        .setReferenceNumber(transaction.getTransactionId())
                                                        .build())
                                        .build();

                        responseObserver.onNext(response);
                        responseObserver.onCompleted();

                } catch (Exception e) {
                        log.error("Error getting transaction status - TransactionID: {}",
                                        request.getTransactionId(), e);
                        responseObserver.onError(e);
                }
        }

        @Override
        public void processBalanceInquiry(BalanceInquiryRequest request,
                        StreamObserver<BalanceInquiryResponse> responseObserver) {
                log.info("Processing balance inquiry - RequestID: {}, Card: ****{}",
                                request.getRequestId(),
                                request.getCardNumber().substring(Math.max(0, request.getCardNumber().length() - 4)));

                try {
                        // Get card details
                        Optional<Card> cardOpt = cardRepository.findActiveCardByCardNumber(request.getCardNumber());

                        if (cardOpt.isEmpty()) {
                                BalanceInquiryResponse response = BalanceInquiryResponse
                                                .newBuilder()
                                                .setSuccess(false)
                                                .setResponseCode("CARD_NOT_FOUND")
                                                .setResponseMessage("Card not found or inactive")
                                                .setRequestId(request.getRequestId())
                                                .build();

                                responseObserver.onNext(response);
                                responseObserver.onCompleted();
                                return;
                        }

                        Card card = cardOpt.get();

                        // Route to issuer bank for balance inquiry
                        BalanceInquiryResponse response = transactionRoutingService
                                        .routeBalanceInquiry(
                                                        card.getIssuerBankId(),
                                                        request);

                        responseObserver.onNext(response);
                        responseObserver.onCompleted();

                        log.info("Balance inquiry processed - RequestID: {}, Success: {}",
                                        request.getRequestId(), response.getSuccess());

                } catch (Exception e) {
                        log.error("Error processing balance inquiry - RequestID: {}", request.getRequestId(), e);
                        responseObserver.onError(e);
                }
        }

        @Override
        public void processPinChange(PinChangeRequest request,
                        StreamObserver<PinChangeResponse> responseObserver) {
                log.info("Processing PIN change - RequestID: {}, Card: ****{}",
                                request.getRequestId(),
                                request.getCardNumber().substring(Math.max(0, request.getCardNumber().length() - 4)));

                try {
                        // Get card details
                        Optional<Card> cardOpt = cardRepository.findActiveCardByCardNumber(request.getCardNumber());

                        if (cardOpt.isEmpty()) {
                                PinChangeResponse response = PinChangeResponse
                                                .newBuilder()
                                                .setSuccess(false)
                                                .setResponseCode("CARD_NOT_FOUND")
                                                .setResponseMessage("Card not found or inactive")
                                                .setRequestId(request.getRequestId())
                                                .build();

                                responseObserver.onNext(response);
                                responseObserver.onCompleted();
                                return;
                        }

                        Card card = cardOpt.get();

                        // Route to issuer bank for PIN change
                        PinChangeResponse response = transactionRoutingService
                                        .routePinChange(
                                                        card.getIssuerBankId(),
                                                        request);

                        responseObserver.onNext(response);
                        responseObserver.onCompleted();

                        log.info("PIN change processed - RequestID: {}, Success: {}",
                                        request.getRequestId(), response.getSuccess());

                } catch (Exception e) {
                        log.error("Error processing PIN change - RequestID: {}", request.getRequestId(), e);
                        responseObserver.onError(e);
                }
        }

        @Override
        public void processInitAuth(InitAuthRequest request, StreamObserver<InitAuthResponse> responseObserver) {
                log.info("Processing InitAuth - RequestID: {}, ATM: {}, Card: ****{}",
                                request.getRequestId(),
                                request.getAtmId(),
                                request.getCardNumber().substring(Math.max(0, request.getCardNumber().length() - 4)));

                try {
                        // 1. Validate card exists in Card Network registry
                        Optional<Card> cardOpt = cardRepository.findByCardNumber(request.getCardNumber());

                        if (cardOpt.isEmpty()) {
                                InitAuthResponse response = buildInitAuthFailureResponse(
                                                request.getRequestId(),
                                                "CARD_NOT_FOUND",
                                                "Card not registered in network");
                                responseObserver.onNext(response);
                                responseObserver.onCompleted();
                                log.warn("InitAuth failed - Card not found: ****{}",
                                                request.getCardNumber().substring(
                                                                Math.max(0, request.getCardNumber().length() - 4)));
                                return;
                        }

                        Card card = cardOpt.get();

                        // 2. Get issuer bank details
                        Optional<IssuerBank> issuerBankOpt = issuerBankRepository.findByBankId(card.getIssuerBankId());

                        if (issuerBankOpt.isEmpty()) {
                                InitAuthResponse response = buildInitAuthFailureResponse(
                                                request.getRequestId(),
                                                "BANK_NOT_FOUND",
                                                "Issuer bank not found for card");
                                responseObserver.onNext(response);
                                responseObserver.onCompleted();
                                log.error("InitAuth failed - Issuer bank not found: {}", card.getIssuerBankId());
                                return;
                        }

                        IssuerBank issuerBank = issuerBankOpt.get();

                        if (!issuerBank.isActive()) {
                                InitAuthResponse response = buildInitAuthFailureResponse(
                                                request.getRequestId(),
                                                "BANK_UNAVAILABLE",
                                                "Issuer bank is currently unavailable");
                                responseObserver.onNext(response);
                                responseObserver.onCompleted();
                                log.warn("InitAuth failed - Issuer bank inactive: {}", issuerBank.getBankName());
                                return;
                        }

                        // 3. Route to issuer bank
                        log.info("Routing InitAuth to issuer bank: {} ({})",
                                        issuerBank.getBankName(), issuerBank.getBankId());

                        com.finsync.bankingsystem.gateway.grpc.IssuerInitAuthResponse issuerResponse = transactionRoutingService
                                        .routeInitAuth(
                                                        card.getIssuerBankId(),
                                                        request);

                        // 4. Build response from issuer bank response
                        InitAuthResponse response = InitAuthResponse.newBuilder()
                                        .setSuccess(issuerResponse.getSuccess())
                                        .setResponseCode(issuerResponse.getResponseCode())
                                        .setResponseMessage(issuerResponse.getResponseMessage())
                                        .setCardHolderName(issuerResponse.getCardHolderName())
                                        .setAccountType(issuerResponse.getAccountType())
                                        .setAccountNumber(issuerResponse.getAccountNumber())
                                        .setCardType(issuerResponse.getCardType())
                                        .setCardStatus(issuerResponse.getCardStatus())
                                        .setMaskedCardNumber(issuerResponse.getMaskedCardNumber())
                                        .setExpiryDate(issuerResponse.getExpiryDate())
                                        .setIssuerBankId(issuerResponse.getBankId())
                                        .setIssuerBankName(issuerResponse.getBankName())
                                        .setRequestId(request.getRequestId())
                                        .build();

                        responseObserver.onNext(response);
                        responseObserver.onCompleted();

                        log.info("InitAuth completed - RequestID: {}, Success: {}, IssuerBank: {}",
                                        request.getRequestId(), response.getSuccess(), issuerBank.getBankName());

                } catch (Exception e) {
                        log.error("Error processing InitAuth - RequestID: {}", request.getRequestId(), e);
                        responseObserver.onError(e);
                }
        }

        private InitAuthResponse buildInitAuthFailureResponse(String requestId, String code, String message) {
                return InitAuthResponse.newBuilder()
                                .setSuccess(false)
                                .setResponseCode(code)
                                .setResponseMessage(message)
                                .setRequestId(requestId)
                                .build();
        }

        @Override
        public void routeToIssuerBank(RoutingRequest request, StreamObserver<RoutingResponse> responseObserver) {

                log.info("Routing to issuer bank - RequestID: {}", request.getRequestId());

                try {
                        Optional<Card> cardOpt = cardRepository.findByCardNumber(request.getCardNumber());

                        if (cardOpt.isEmpty()) {
                                RoutingResponse response = RoutingResponse.newBuilder()
                                                .setRouted(false)
                                                .setResponseMessage("Card not found")
                                                .build();

                                responseObserver.onNext(response);
                                responseObserver.onCompleted();
                                return;
                        }

                        Card card = cardOpt.get();
                        Optional<IssuerBank> bankOpt = issuerBankRepository.findByBankId(card.getIssuerBankId());

                        if (bankOpt.isEmpty()) {
                                RoutingResponse response = RoutingResponse.newBuilder()
                                                .setRouted(false)
                                                .setResponseMessage("Issuer bank not found")
                                                .build();

                                responseObserver.onNext(response);
                                responseObserver.onCompleted();
                                return;
                        }

                        IssuerBank bank = bankOpt.get();
                        RoutingResponse response = RoutingResponse.newBuilder()
                                        .setRouted(true)
                                        .setIssuerBankId(bank.getBankId())
                                        .setIssuerBankEndpoint(bank.getGrpcEndpoint())
                                        .setResponseMessage("Successfully routed to issuer bank")
                                        .build();

                        responseObserver.onNext(response);
                        responseObserver.onCompleted();

                } catch (Exception e) {
                        log.error("Error routing to issuer bank - RequestID: {}", request.getRequestId(), e);
                        responseObserver.onError(e);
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

        private void updateTransactionStatus(Transaction transaction,
                        com.finsync.bankingsystem.cardnetwork.model.TransactionStatus status, String responseCode) {
                transaction.setStatus(status);
                transaction.setResponseCode(responseCode);
                transaction.setUpdatedAt(LocalDateTime.now());
                transaction.markNotNew(); // Ensure update, not insert
                transactionRepository.save(transaction);
        }
}
