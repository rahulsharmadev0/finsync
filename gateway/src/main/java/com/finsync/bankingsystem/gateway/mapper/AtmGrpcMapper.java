package com.finsync.bankingsystem.gateway.mapper;

import com.finsync.bankingsystem.gateway.dto.*;
import com.finsync.bankingsystem.gateway.grpc.atm.*;
import org.mapstruct.*;

import java.math.BigDecimal;

/**
 * MapStruct mapper for converting between gRPC messages and internal DTOs.
 * This mapper eliminates manual builder patterns and provides compile-time safety.
 */
@Mapper(
    componentModel = "spring",
    unmappedTargetPolicy = ReportingPolicy.IGNORE,
    nullValuePropertyMappingStrategy = NullValuePropertyMappingStrategy.IGNORE
)
public interface AtmGrpcMapper {
    
    // ======== Authentication Mappings ========
    
    @Mapping(target = "atmId", source = "atmId")
    @Mapping(target = "cardNumber", source = "cardNumber")
    @Mapping(target = "expiry", source = "expiry")
    @Mapping(target = "cvvHash", source = "cvvHash")
    AuthInitDto.AuthInitRequest toDto(AuthInitRequest grpcRequest);
    
    @Mapping(target = "sessionToken", source = "sessionToken")
    @Mapping(target = "sessionExpiresAt", source = "sessionExpiresAt")
    @Mapping(target = "cardHolderName", source = "cardHolderName")
    @Mapping(target = "accountType", source = "accountType", qualifiedByName = "mapAccountType")
    @Mapping(target = "accountNumber", source = "accountNumber")
    @Mapping(target = "cardType", source = "cardType", qualifiedByName = "mapCardType")
    @Mapping(target = "cardStatus", source = "cardStatus", qualifiedByName = "mapCardStatus")
    @Mapping(target = "maskedCardNumber", source = "maskedCardNumber")
    @Mapping(target = "expiryDate", source = "expiryDate")
    @Mapping(target = "status", source = "status", qualifiedByName = "mapTransactionStatus")
    AuthInitResponse toGrpc(AuthInitDto.AuthInitResponse dtoResponse);
    
    // ======== Withdrawal Mappings ========
    
    @Mapping(target = "sessionToken", source = "grpcRequest.sessionToken")
    @Mapping(target = "atmId", source = "atmId")
    @Mapping(target = "amount", source = "grpcRequest.amount.value")
    @Mapping(target = "encryptedPin", source = "grpcRequest.encryptedPin")
    WithdrawDto.WithdrawRequest toWithdrawDto(WithdrawRequest grpcRequest, String atmId);
    
    @Mapping(target = "status", source = "status", qualifiedByName = "mapTransactionStatus")
    @Mapping(target = "transactionId", source = "transactionId")
    @Mapping(target = "timestamp", expression = "java(System.currentTimeMillis())")
    @Mapping(target = "balance", source = "balanceAfter", qualifiedByName = "toAmount")
    @Mapping(target = "withdrawnAmount", source = "amount", qualifiedByName = "toAmount")
    @Mapping(target = "accountNumber", constant = "")
    WithdrawResponse toWithdrawGrpc(WithdrawDto.WithdrawResponse dtoResponse);
    
    // ======== Deposit Mappings ========
    
    @Mapping(target = "sessionToken", source = "grpcRequest.sessionToken")
    @Mapping(target = "atmId", source = "atmId")
    @Mapping(target = "amount", source = "grpcRequest.amount.value")
    @Mapping(target = "encryptedPin", source = "grpcRequest.encryptedPin")
    DepositDto.DepositRequest toDepositDto(DepositRequest grpcRequest, String atmId);
    
    @Mapping(target = "status", source = "status", qualifiedByName = "mapTransactionStatus")
    @Mapping(target = "transactionId", source = "transactionId")
    @Mapping(target = "timestamp", expression = "java(System.currentTimeMillis())")
    @Mapping(target = "balance", source = "balanceAfter", qualifiedByName = "toAmount")
    @Mapping(target = "depositAmount", source = "amount", qualifiedByName = "toAmount")
    @Mapping(target = "accountNumber", constant = "")
    DepositResponse toDepositGrpc(DepositDto.DepositResponse dtoResponse);
    
    // ======== Transfer Mappings ========
    
    @Mapping(target = "sessionToken", source = "grpcRequest.sessionToken")
    @Mapping(target = "atmId", source = "atmId")
    @Mapping(target = "recipientAccountNumber", source = "grpcRequest.recipientAccountNumber")
    @Mapping(target = "recipientBankIfsc", source = "grpcRequest.recipientIfsc")
    @Mapping(target = "amount", source = "grpcRequest.amount.value")
    @Mapping(target = "currency", constant = "INR")
    @Mapping(target = "encryptedPin", source = "grpcRequest.encryptedPin")
    TransferDto.TransferRequest toTransferDto(TransferRequest grpcRequest, String atmId);
    
    @Mapping(target = "status", source = "status", qualifiedByName = "mapTransactionStatusEnum")
    @Mapping(target = "transactionId", source = "transactionId")
    @Mapping(target = "timestamp", expression = "java(System.currentTimeMillis())")
    @Mapping(target = "balance", source = "balanceAfter", qualifiedByName = "toAmountNullable")
    @Mapping(target = "recipientAccount", source = "recipientAccountNumber")
    @Mapping(target = "transferredAmount", source = "amount", qualifiedByName = "toAmount")
    @Mapping(target = "senderAccount", constant = "")
    TransferResponse toTransferGrpc(TransferDto.TransferResponse dtoResponse);
    
    // ======== Balance Mappings ========
    
    @Mapping(target = "availableBalance", source = "availableBalance", qualifiedByName = "toAmount")
    @Mapping(target = "totalBalance", source = "balance", qualifiedByName = "toAmount")
    @Mapping(target = "holdAmount", source = "holdAmount", qualifiedByName = "toAmount")
    @Mapping(target = "accountType", source = "accountType", qualifiedByName = "mapAccountType")
    @Mapping(target = "accountNumber", source = "accountNumber")
    com.finsync.bankingsystem.gateway.grpc.atm.BalanceResponse toBalanceGrpc(com.finsync.bankingsystem.gateway.dto.BalanceResponse dtoResponse);
    
    // ======== PIN Change Mappings ========
    
    @Mapping(target = "sessionToken", source = "grpcRequest.sessionToken")
    @Mapping(target = "atmId", source = "atmId")
    @Mapping(target = "encryptedOldPin", source = "grpcRequest.encryptedOldPin")
    @Mapping(target = "encryptedNewPin", source = "grpcRequest.encryptedNewPin")
    PinChangeDto.PinChangeRequest toPinChangeDto(PinChangeRequest grpcRequest, String atmId);
    
    @Mapping(target = "status", source = "status", qualifiedByName = "mapTransactionStatus")
    @Mapping(target = "message", source = "message")
    PinChangeResponse toPinChangeGrpc(PinChangeDto.PinChangeResponse dtoResponse);
    
    // ======== Custom Mapping Methods ========
    
    @Named("toAmount")
    default Amount toAmount(BigDecimal value) {
        if (value == null) return Amount.newBuilder().setValue(0.0).setCurrency("INR").build();
        return Amount.newBuilder()
            .setValue(value.doubleValue())
            .setCurrency("INR")
            .build();
    }
    
    @Named("toAmountNullable")
    default Amount toAmountNullable(BigDecimal value) {
        if (value == null) return Amount.newBuilder().setValue(0.0).setCurrency("INR").build();
        return Amount.newBuilder()
            .setValue(value.doubleValue())
            .setCurrency("INR")
            .build();
    }
    
    @Named("mapAccountType")
    default AccountType mapAccountType(String accountType) {
        if (accountType == null) return AccountType.ACCOUNT_TYPE_UNSPECIFIED;
        return switch (accountType.toUpperCase()) {
            case "SAVINGS" -> AccountType.SAVINGS;
            case "CURRENT" -> AccountType.CURRENT;
            case "SALARY" -> AccountType.SALARY;
            default -> AccountType.ACCOUNT_TYPE_UNSPECIFIED;
        };
    }
    
    @Named("mapCardType")
    default CardType mapCardType(String cardType) {
        if (cardType == null) return CardType.CARD_TYPE_UNSPECIFIED;
        return switch (cardType.toUpperCase()) {
            case "CREDIT" -> CardType.CREDIT;
            case "DEBIT" -> CardType.DEBIT;
            default -> CardType.CARD_TYPE_UNSPECIFIED;
        };
    }
    
    @Named("mapCardStatus")
    default CardStatus mapCardStatus(String cardStatus) {
        if (cardStatus == null) return CardStatus.CARD_STATUS_UNSPECIFIED;
        return switch (cardStatus.toUpperCase()) {
            case "ACTIVE" -> CardStatus.ACTIVE;
            case "SUSPENDED" -> CardStatus.SUSPENDED;
            case "CLOSED" -> CardStatus.CLOSED;
            case "EXPIRED" -> CardStatus.EXPIRED;
            case "BLOCKED" -> CardStatus.BLOCKED;
            case "PENDING_ACTIVATION" -> CardStatus.PENDING_ACTIVATION;
            default -> CardStatus.CARD_STATUS_UNSPECIFIED;
        };
    }
    
    @Named("mapTransactionStatus")
    default TransactionStatus mapTransactionStatus(String status) {
        if (status == null) return TransactionStatus.TRANSACTION_STATUS_UNSPECIFIED;
        return switch (status.toUpperCase()) {
            case "PENDING" -> TransactionStatus.PENDING;
            case "APPROVED", "SUCCESS", "COMPLETED" -> TransactionStatus.APPROVED;
            case "DECLINED" -> TransactionStatus.DECLINED;
            case "FAILED" -> TransactionStatus.FAILED;
            case "REVERSED" -> TransactionStatus.REVERSED;
            case "FLAGGED" -> TransactionStatus.FLAGGED;
            default -> TransactionStatus.TRANSACTION_STATUS_UNSPECIFIED;
        };
    }
    
    @Named("mapTransactionStatusEnum")
    default TransactionStatus mapTransactionStatusEnum(com.finsync.bankingsystem.gateway.domain.model.Transaction.TransactionStatus status) {
        if (status == null) return TransactionStatus.TRANSACTION_STATUS_UNSPECIFIED;
        return switch (status) {
            case PENDING -> TransactionStatus.PENDING;
            case APPROVED -> TransactionStatus.APPROVED;
            case DECLINED -> TransactionStatus.DECLINED;
            case FAILED -> TransactionStatus.FAILED;
            case REVERSED -> TransactionStatus.REVERSED;
            case FLAGGED -> TransactionStatus.FLAGGED;
        };
    }
}
