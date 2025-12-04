package com.finsync.bankingsystem.cardnetwork.service;

import com.finsync.bankingsystem.cardnetwork.grpc.*;
import com.finsync.bankingsystem.cardnetwork.model.*;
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
    public void validateCard(CardValidationRequest request, StreamObserver<CardValidationResponse> responseObserver) {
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
    public void processWithdrawal(WithdrawalRequest request, StreamObserver<TransactionResponse> responseObserver) {
        log.info("Processing withdrawal - RequestID: {}, TxnID: {}, Amount: {}",
                request.getRequestId(), request.getTransactionId(), request.getAmount());

        try {
            // Create transaction record using Gateway's transaction ID (if provided)
            String transactionId = (request.getTransactionId() != null && !request.getTransactionId().isEmpty())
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
                    .status(TransactionStatus.PENDING)
                    .createdAt(LocalDateTime.now())
                    .build();

            transaction = transactionRepository.save(transaction);

            // Get card details and route to issuer bank
            Optional<Card> cardOpt = cardRepository.findActiveCardByCardNumber(request.getCardNumber());

            if (cardOpt.isEmpty()) {
                TransactionResponse response = buildFailureResponse(
                        transaction.getTransactionId(),
                        request.getRequestId(),
                        "CARD_NOT_FOUND",
                        "Card not found or inactive",
                        request.getAmount());

                updateTransactionStatus(transaction, TransactionStatus.FAILED, "CARD_NOT_FOUND");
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
            TransactionStatus status = response.getSuccess() ? TransactionStatus.SUCCESS : TransactionStatus.FAILED;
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
            String transactionId = (request.getTransactionId() != null && !request.getTransactionId().isEmpty())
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
                    .status(TransactionStatus.PENDING)
                    .createdAt(LocalDateTime.now())
                    .build();

            transaction = transactionRepository.save(transaction);

            // Get card details and route to issuer bank
            Optional<Card> cardOpt = cardRepository.findActiveCardByCardNumber(request.getCardNumber());

            if (cardOpt.isEmpty()) {
                TransactionResponse response = buildFailureResponse(
                        transaction.getTransactionId(),
                        request.getRequestId(),
                        "CARD_NOT_FOUND",
                        "Card not found or inactive",
                        request.getAmount());

                updateTransactionStatus(transaction, TransactionStatus.FAILED, "CARD_NOT_FOUND");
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
            TransactionStatus status = response.getSuccess() ? TransactionStatus.SUCCESS : TransactionStatus.FAILED;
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
    public void processFundTransfer(FundTransferRequest request, StreamObserver<TransactionResponse> responseObserver) {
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
                    .status(TransactionStatus.PENDING)
                    .createdAt(LocalDateTime.now())
                    .build();

            transaction = transactionRepository.save(transaction);

            // Get sender card details
            Optional<Card> cardOpt = cardRepository.findActiveCardByCardNumber(request.getSenderCardNumber());

            if (cardOpt.isEmpty()) {
                TransactionResponse response = buildFailureResponse(
                        transaction.getTransactionId(),
                        request.getRequestId(),
                        "CARD_NOT_FOUND",
                        "Sender card not found or inactive",
                        request.getAmount());

                updateTransactionStatus(transaction, TransactionStatus.FAILED, "CARD_NOT_FOUND");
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
            TransactionStatus status = response.getSuccess() ? TransactionStatus.SUCCESS : TransactionStatus.FAILED;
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
                        .setStatus("NOT_FOUND")
                        .setResponseMessage("Transaction not found")
                        .setTimestamp(System.currentTimeMillis())
                        .build();

                responseObserver.onNext(response);
                responseObserver.onCompleted();
                return;
            }

            Transaction transaction = transactionOpt.get();

            TransactionStatusResponse response = TransactionStatusResponse.newBuilder()
                    .setTransactionId(transaction.getTransactionId())
                    .setStatus(transaction.getStatus().name())
                    .setResponseMessage(
                            transaction.getResponseMessage() != null ? transaction.getResponseMessage() : "")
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
            StreamObserver<com.finsync.bankingsystem.gateway.grpc.BalanceInquiryResponse> responseObserver) {
        log.info("Processing balance inquiry - RequestID: {}, Card: ****{}",
                request.getRequestId(),
                request.getCardNumber().substring(Math.max(0, request.getCardNumber().length() - 4)));

        try {
            // Get card details
            Optional<Card> cardOpt = cardRepository.findActiveCardByCardNumber(request.getCardNumber());

            if (cardOpt.isEmpty()) {
                com.finsync.bankingsystem.gateway.grpc.BalanceInquiryResponse response = com.finsync.bankingsystem.gateway.grpc.BalanceInquiryResponse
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
            com.finsync.bankingsystem.gateway.grpc.BalanceInquiryResponse response = transactionRoutingService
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
            StreamObserver<com.finsync.bankingsystem.gateway.grpc.PinChangeResponse> responseObserver) {
        log.info("Processing PIN change - RequestID: {}, Card: ****{}",
                request.getRequestId(),
                request.getCardNumber().substring(Math.max(0, request.getCardNumber().length() - 4)));

        try {
            // Get card details
            Optional<Card> cardOpt = cardRepository.findActiveCardByCardNumber(request.getCardNumber());

            if (cardOpt.isEmpty()) {
                com.finsync.bankingsystem.gateway.grpc.PinChangeResponse response = com.finsync.bankingsystem.gateway.grpc.PinChangeResponse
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
            com.finsync.bankingsystem.gateway.grpc.PinChangeResponse response = transactionRoutingService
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
                .setSuccess(false)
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

    private void updateTransactionStatus(Transaction transaction, TransactionStatus status, String responseCode) {
        transaction.setStatus(status);
        transaction.setResponseCode(responseCode);
        transaction.setUpdatedAt(LocalDateTime.now());
        transactionRepository.save(transaction);
    }
}
