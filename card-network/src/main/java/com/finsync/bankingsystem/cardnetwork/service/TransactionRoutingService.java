package com.finsync.bankingsystem.cardnetwork.service;

import com.finsync.bankingsystem.cardnetwork.grpc.*;
import com.finsync.bankingsystem.cardnetwork.model.IssuerBank;
import com.finsync.bankingsystem.cardnetwork.model.Transaction;
import com.finsync.bankingsystem.cardnetwork.repository.IssuerBankRepository;
import io.grpc.ManagedChannel;
import io.grpc.ManagedChannelBuilder;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;

import java.util.Optional;
import java.util.concurrent.TimeUnit;

/**
 * Service for routing transactions to issuer banks
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class TransactionRoutingService {

    private final IssuerBankRepository issuerBankRepository;

    /**
     * Route withdrawal transaction to issuer bank
     */
    public TransactionResponse routeWithdrawal(String issuerBankId, Transaction transaction, 
                                               WithdrawalRequest request) {
        log.info("Routing withdrawal to bank: {} for transaction: {}", 
            issuerBankId, transaction.getTransactionId());
        
        Optional<IssuerBank> bankOpt = issuerBankRepository.findActiveBankById(issuerBankId);
        
        if (bankOpt.isEmpty()) {
            log.error("Issuer bank not found or inactive: {}", issuerBankId);
            return buildFailureResponse(transaction.getTransactionId(), request.getRequestId(),
                "BANK_NOT_FOUND", "Issuer bank not found or unavailable", request.getAmount());
        }
        
        IssuerBank bank = bankOpt.get();
        
        try {
            // In a real implementation, this would make a gRPC call to the issuer bank
            // For now, we'll simulate a successful response
            log.info("Connecting to issuer bank endpoint: {}", bank.getGrpcEndpoint());
            
            // Simulate bank processing
            boolean approved = simulateBankApproval(request.getAmount());
            
            if (approved) {
                return TransactionResponse.newBuilder()
                    .setSuccess(true)
                    .setTransactionId(transaction.getTransactionId())
                    .setRequestId(request.getRequestId())
                    .setResponseCode("SUCCESS")
                    .setResponseMessage("Withdrawal approved")
                    .setAmount(request.getAmount())
                    .setBalance(5000.0) // Simulated remaining balance
                    .setTimestamp(System.currentTimeMillis())
                    .setDetails(TransactionDetails.newBuilder()
                        .setBankName(bank.getBankName())
                        .setTransactionType("WITHDRAWAL")
                        .setReferenceNumber(transaction.getTransactionId())
                        .build())
                    .build();
            } else {
                return buildFailureResponse(transaction.getTransactionId(), request.getRequestId(),
                    "INSUFFICIENT_FUNDS", "Insufficient funds in account", request.getAmount());
            }
            
        } catch (Exception e) {
            log.error("Error routing withdrawal to bank: {}", issuerBankId, e);
            return buildFailureResponse(transaction.getTransactionId(), request.getRequestId(),
                "ROUTING_ERROR", "Error communicating with issuer bank", request.getAmount());
        }
    }

    /**
     * Route deposit transaction to issuer bank
     */
    public TransactionResponse routeDeposit(String issuerBankId, Transaction transaction, 
                                           DepositRequest request) {
        log.info("Routing deposit to bank: {} for transaction: {}", 
            issuerBankId, transaction.getTransactionId());
        
        Optional<IssuerBank> bankOpt = issuerBankRepository.findActiveBankById(issuerBankId);
        
        if (bankOpt.isEmpty()) {
            log.error("Issuer bank not found or inactive: {}", issuerBankId);
            return buildFailureResponse(transaction.getTransactionId(), request.getRequestId(),
                "BANK_NOT_FOUND", "Issuer bank not found or unavailable", request.getAmount());
        }
        
        IssuerBank bank = bankOpt.get();
        
        try {
            log.info("Connecting to issuer bank endpoint: {}", bank.getGrpcEndpoint());
            
            // Simulate successful deposit
            return TransactionResponse.newBuilder()
                .setSuccess(true)
                .setTransactionId(transaction.getTransactionId())
                .setRequestId(request.getRequestId())
                .setResponseCode("SUCCESS")
                .setResponseMessage("Deposit accepted")
                .setAmount(request.getAmount())
                .setBalance(10000.0) // Simulated new balance
                .setTimestamp(System.currentTimeMillis())
                .setDetails(TransactionDetails.newBuilder()
                    .setBankName(bank.getBankName())
                    .setTransactionType("DEPOSIT")
                    .setReferenceNumber(transaction.getTransactionId())
                    .build())
                .build();
            
        } catch (Exception e) {
            log.error("Error routing deposit to bank: {}", issuerBankId, e);
            return buildFailureResponse(transaction.getTransactionId(), request.getRequestId(),
                "ROUTING_ERROR", "Error communicating with issuer bank", request.getAmount());
        }
    }

    /**
     * Route fund transfer to sender and recipient banks
     */
    public TransactionResponse routeFundTransfer(String senderBankId, String recipientBankId,
                                                Transaction transaction, FundTransferRequest request) {
        log.info("Routing fund transfer - Sender Bank: {}, Recipient Bank: {}, Transaction: {}", 
            senderBankId, recipientBankId, transaction.getTransactionId());
        
        Optional<IssuerBank> senderBankOpt = issuerBankRepository.findActiveBankById(senderBankId);
        Optional<IssuerBank> recipientBankOpt = issuerBankRepository.findActiveBankById(recipientBankId);
        
        if (senderBankOpt.isEmpty()) {
            log.error("Sender bank not found or inactive: {}", senderBankId);
            return buildFailureResponse(transaction.getTransactionId(), request.getRequestId(),
                "SENDER_BANK_NOT_FOUND", "Sender bank not found or unavailable", request.getAmount());
        }
        
        if (recipientBankOpt.isEmpty()) {
            log.error("Recipient bank not found or inactive: {}", recipientBankId);
            return buildFailureResponse(transaction.getTransactionId(), request.getRequestId(),
                "RECIPIENT_BANK_NOT_FOUND", "Recipient bank not found or unavailable", request.getAmount());
        }
        
        IssuerBank senderBank = senderBankOpt.get();
        IssuerBank recipientBank = recipientBankOpt.get();
        
        try {
            log.info("Connecting to sender bank: {}", senderBank.getGrpcEndpoint());
            log.info("Connecting to recipient bank: {}", recipientBank.getGrpcEndpoint());
            
            // Simulate fund transfer processing
            boolean senderApproved = simulateBankApproval(request.getAmount());
            boolean recipientAccepted = true; // Recipient usually accepts
            
            if (senderApproved && recipientAccepted) {
                return TransactionResponse.newBuilder()
                    .setSuccess(true)
                    .setTransactionId(transaction.getTransactionId())
                    .setRequestId(request.getRequestId())
                    .setResponseCode("SUCCESS")
                    .setResponseMessage("Fund transfer completed successfully")
                    .setAmount(request.getAmount())
                    .setBalance(3000.0) // Simulated remaining balance
                    .setTimestamp(System.currentTimeMillis())
                    .setDetails(TransactionDetails.newBuilder()
                        .setAccountNumber(request.getRecipientAccountNumber())
                        .setBankName(recipientBank.getBankName())
                        .setTransactionType("FUND_TRANSFER")
                        .setReferenceNumber(transaction.getTransactionId())
                        .build())
                    .build();
            } else {
                return buildFailureResponse(transaction.getTransactionId(), request.getRequestId(),
                    "TRANSFER_FAILED", "Fund transfer could not be completed", request.getAmount());
            }
            
        } catch (Exception e) {
            log.error("Error routing fund transfer", e);
            return buildFailureResponse(transaction.getTransactionId(), request.getRequestId(),
                "ROUTING_ERROR", "Error communicating with banks", request.getAmount());
        }
    }

    /**
     * Simulate bank approval logic
     * In production, this would involve actual gRPC calls to issuer banks
     */
    private boolean simulateBankApproval(double amount) {
        // Simulate approval based on amount (for demo purposes)
        // In real scenario, this would be determined by the issuer bank
        return amount <= 10000.0; // Approve if amount is <= 10000
    }

    private TransactionResponse buildFailureResponse(String transactionId, String requestId,
                                                     String responseCode, String message, double amount) {
        return TransactionResponse.newBuilder()
            .setSuccess(false)
            .setTransactionId(transactionId)
            .setRequestId(requestId)
            .setResponseCode(responseCode)
            .setResponseMessage(message)
            .setAmount(amount)
            .setBalance(0.0)
            .setTimestamp(System.currentTimeMillis())
            .build();
    }
}
