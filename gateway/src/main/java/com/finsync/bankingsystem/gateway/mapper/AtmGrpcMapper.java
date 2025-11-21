package com.finsync.bankingsystem.gateway.mapper;

import com.finsync.bankingsystem.gateway.dto.*;
import com.finsync.bankingsystem.gateway.grpc.atm.*;

import java.math.BigDecimal;

/**
 * Manual mapper for converting between gRPC messages and internal DTOs.
 * Replaced MapStruct with explicit, hard-coded static mapping methods.
 */
public final class AtmGrpcMapper {

    private AtmGrpcMapper() {
    }

    // ======== Authentication Mappings ========

    public static AuthInitDto.AuthInitRequest toDto(AuthInitRequest grpcRequest) {
        if (grpcRequest == null)
            return null;
        return AuthInitDto.AuthInitRequest.builder()
                .atmId(grpcRequest.getAtmId())
                .cardNumber(grpcRequest.getCardNumber())
                .expiry(grpcRequest.getExpiry())
                .cvvHash(grpcRequest.getCvvHash())
                .build();
    }

    public static AuthInitResponse toGrpc(AuthInitDto.AuthInitResponse dtoResponse) {
        if (dtoResponse == null)
            return AuthInitResponse.newBuilder().build();
        AuthInitResponse.Builder b = AuthInitResponse.newBuilder();
        if (dtoResponse.getSessionToken() != null)
            b.setSessionToken(dtoResponse.getSessionToken());
        if (dtoResponse.getSessionExpiresAt() != null)
            b.setSessionExpiresAt(dtoResponse.getSessionExpiresAt());
        if (dtoResponse.getCardHolderName() != null)
            b.setCardHolderName(dtoResponse.getCardHolderName());
        b.setAccountType(mapAccountType(dtoResponse.getAccountType()));
        if (dtoResponse.getAccountNumber() != null)
            b.setAccountNumber(dtoResponse.getAccountNumber());
        b.setCardType(mapCardType(dtoResponse.getCardType()));
        b.setCardStatus(mapCardStatus(dtoResponse.getCardStatus()));
        if (dtoResponse.getMaskedCardNumber() != null)
            b.setMaskedCardNumber(dtoResponse.getMaskedCardNumber());
        if (dtoResponse.getExpiryDate() != null)
            b.setExpiryDate(dtoResponse.getExpiryDate());
        b.setStatus(mapTransactionStatus(dtoResponse.getStatus()));
        return b.build();
    }

    // ======== Withdrawal Mappings ========

    public static WithdrawDto.WithdrawRequest toWithdrawDto(WithdrawRequest grpcRequest, String atmId) {
        if (grpcRequest == null)
            return null;
        return WithdrawDto.WithdrawRequest.builder()
                .sessionToken(grpcRequest.getSessionToken())
                .atmId(atmId)
                .amount(grpcRequest.hasAmount() ? BigDecimal.valueOf(grpcRequest.getAmount().getValue()) : null)
                .encryptedPin(grpcRequest.getEncryptedPin())
                .build();
    }

    public static WithdrawResponse toWithdrawGrpc(WithdrawDto.WithdrawResponse dtoResponse) {
        WithdrawResponse.Builder b = WithdrawResponse.newBuilder();
        if (dtoResponse == null)
            return b.build();
        b.setStatus(mapTransactionStatus(dtoResponse.getStatus()));
        if (dtoResponse.getTransactionId() != null)
            b.setTransactionId(dtoResponse.getTransactionId());
        b.setTimestamp(System.currentTimeMillis());
        if (dtoResponse.getBalanceAfter() != null)
            b.setBalance(toAmount(dtoResponse.getBalanceAfter()));
        if (dtoResponse.getAmount() != null)
            b.setWithdrawnAmount(toAmount(dtoResponse.getAmount()));
        b.setAccountNumber("");
        return b.build();
    }

    // ======== Deposit Mappings ========

    public static DepositDto.DepositRequest toDepositDto(DepositRequest grpcRequest, String atmId) {
        if (grpcRequest == null)
            return null;
        return DepositDto.DepositRequest.builder()
                .sessionToken(grpcRequest.getSessionToken())
                .atmId(atmId)
                .amount(grpcRequest.hasAmount() ? BigDecimal.valueOf(grpcRequest.getAmount().getValue()) : null)
                .encryptedPin(grpcRequest.getEncryptedPin())
                .build();
    }

    public static DepositResponse toDepositGrpc(DepositDto.DepositResponse dtoResponse) {
        DepositResponse.Builder b = DepositResponse.newBuilder();
        if (dtoResponse == null)
            return b.build();
        b.setStatus(mapTransactionStatus(dtoResponse.getStatus()));
        if (dtoResponse.getTransactionId() != null)
            b.setTransactionId(dtoResponse.getTransactionId());
        b.setTimestamp(System.currentTimeMillis());
        if (dtoResponse.getBalanceAfter() != null)
            b.setBalance(toAmount(dtoResponse.getBalanceAfter()));
        if (dtoResponse.getAmount() != null)
            b.setDepositAmount(toAmount(dtoResponse.getAmount()));
        b.setAccountNumber("");
        return b.build();
    }

    // ======== Transfer Mappings ========

    public static TransferDto.TransferRequest toTransferDto(TransferRequest grpcRequest, String atmId) {
        if (grpcRequest == null)
            return null;
        return TransferDto.TransferRequest.builder()
                .sessionToken(grpcRequest.getSessionToken())
                .atmId(atmId)
                .recipientAccountNumber(grpcRequest.getRecipientAccountNumber())
                .recipientBankIfsc(grpcRequest.getRecipientIfsc())
                .amount(grpcRequest.hasAmount() ? BigDecimal.valueOf(grpcRequest.getAmount().getValue()) : null)
                .currency("INR")
                .encryptedPin(grpcRequest.getEncryptedPin())
                .build();
    }

    public static TransferResponse toTransferGrpc(TransferDto.TransferResponse dtoResponse) {
        TransferResponse.Builder b = TransferResponse.newBuilder();
        if (dtoResponse == null)
            return b.build();
        b.setStatus(mapTransactionStatusEnum(dtoResponse.getStatus()));
        if (dtoResponse.getTransactionId() != null)
            b.setTransactionId(dtoResponse.getTransactionId());
        b.setTimestamp(System.currentTimeMillis());
        if (dtoResponse.getBalanceAfter() != null)
            b.setBalance(toAmountNullable(dtoResponse.getBalanceAfter()));
        if (dtoResponse.getRecipientAccountNumber() != null)
            b.setRecipientAccount(dtoResponse.getRecipientAccountNumber());
        if (dtoResponse.getAmount() != null)
            b.setTransferredAmount(toAmount(dtoResponse.getAmount()));
        b.setSenderAccount("");
        return b.build();
    }

    // ======== Balance Mappings ========

    public static com.finsync.bankingsystem.gateway.grpc.atm.BalanceResponse toBalanceGrpc(
            com.finsync.bankingsystem.gateway.dto.BalanceResponse dtoResponse) {
        com.finsync.bankingsystem.gateway.grpc.atm.BalanceResponse.Builder b = com.finsync.bankingsystem.gateway.grpc.atm.BalanceResponse
                .newBuilder();
        if (dtoResponse == null)
            return b.build();
        if (dtoResponse.getAvailableBalance() != null)
            b.setAvailableBalance(toAmount(dtoResponse.getAvailableBalance()));
        if (dtoResponse.getBalance() != null)
            b.setTotalBalance(toAmount(dtoResponse.getBalance()));
        if (dtoResponse.getHoldAmount() != null)
            b.setHoldAmount(toAmount(dtoResponse.getHoldAmount()));
        b.setAccountType(mapAccountType(dtoResponse.getAccountType()));
        if (dtoResponse.getAccountNumber() != null)
            b.setAccountNumber(dtoResponse.getAccountNumber());
        return b.build();
    }

    // ======== PIN Change Mappings ========

    public static PinChangeDto.PinChangeRequest toPinChangeDto(PinChangeRequest grpcRequest, String atmId) {
        if (grpcRequest == null)
            return null;
        return PinChangeDto.PinChangeRequest.builder()
                .sessionToken(grpcRequest.getSessionToken())
                .atmId(atmId)
                .encryptedOldPin(grpcRequest.getEncryptedOldPin())
                .encryptedNewPin(grpcRequest.getEncryptedNewPin())
                .build();
    }

    public static PinChangeResponse toPinChangeGrpc(PinChangeDto.PinChangeResponse dtoResponse) {
        PinChangeResponse.Builder b = PinChangeResponse.newBuilder();
        if (dtoResponse == null)
            return b.build();
        b.setStatus(mapTransactionStatus(dtoResponse.getStatus()));
        if (dtoResponse.getMessage() != null)
            b.setMessage(dtoResponse.getMessage());
        return b.build();
    }

    // ======== Custom Mapping Methods ========

    public static Amount toAmount(BigDecimal value) {
        if (value == null)
            return Amount.newBuilder().setValue(0.0).setCurrency("INR").build();
        return Amount.newBuilder()
                .setValue(value.doubleValue())
                .setCurrency("INR")
                .build();
    }

    public static Amount toAmountNullable(BigDecimal value) {
        if (value == null)
            return Amount.newBuilder().setValue(0.0).setCurrency("INR").build();
        return Amount.newBuilder()
                .setValue(value.doubleValue())
                .setCurrency("INR")
                .build();
    }

    public static AccountType mapAccountType(String accountType) {
        if (accountType == null)
            return AccountType.ACCOUNT_TYPE_UNSPECIFIED;
        switch (accountType.toUpperCase()) {
            case "SAVINGS":
                return AccountType.SAVINGS;
            case "CURRENT":
                return AccountType.CURRENT;
            case "SALARY":
                return AccountType.SALARY;
            default:
                return AccountType.ACCOUNT_TYPE_UNSPECIFIED;
        }
    }

    public static CardType mapCardType(String cardType) {
        if (cardType == null)
            return CardType.CARD_TYPE_UNSPECIFIED;
        switch (cardType.toUpperCase()) {
            case "CREDIT":
                return CardType.CREDIT;
            case "DEBIT":
                return CardType.DEBIT;
            default:
                return CardType.CARD_TYPE_UNSPECIFIED;
        }
    }

    public static CardStatus mapCardStatus(String cardStatus) {
        if (cardStatus == null)
            return CardStatus.CARD_STATUS_UNSPECIFIED;
        switch (cardStatus.toUpperCase()) {
            case "ACTIVE":
                return CardStatus.ACTIVE;
            case "SUSPENDED":
                return CardStatus.SUSPENDED;
            case "CLOSED":
                return CardStatus.CLOSED;
            case "EXPIRED":
                return CardStatus.EXPIRED;
            case "BLOCKED":
                return CardStatus.BLOCKED;
            case "PENDING_ACTIVATION":
                return CardStatus.PENDING_ACTIVATION;
            default:
                return CardStatus.CARD_STATUS_UNSPECIFIED;
        }
    }

    public static TransactionStatus mapTransactionStatus(String status) {
        if (status == null)
            return TransactionStatus.TRANSACTION_STATUS_UNSPECIFIED;
        switch (status.toUpperCase()) {
            case "PENDING":
                return TransactionStatus.PENDING;
            case "APPROVED":
            case "SUCCESS":
            case "COMPLETED":
                return TransactionStatus.APPROVED;
            case "DECLINED":
                return TransactionStatus.DECLINED;
            case "FAILED":
                return TransactionStatus.FAILED;
            case "REVERSED":
                return TransactionStatus.REVERSED;
            case "FLAGGED":
                return TransactionStatus.FLAGGED;
            default:
                return TransactionStatus.TRANSACTION_STATUS_UNSPECIFIED;
        }
    }

    public static TransactionStatus mapTransactionStatusEnum(
            com.finsync.bankingsystem.gateway.domain.model.Transaction.TransactionStatus status) {
        if (status == null)
            return TransactionStatus.TRANSACTION_STATUS_UNSPECIFIED;
        switch (status) {
            case PENDING:
                return TransactionStatus.PENDING;
            case APPROVED:
                return TransactionStatus.APPROVED;
            case DECLINED:
                return TransactionStatus.DECLINED;
            case FAILED:
                return TransactionStatus.FAILED;
            case REVERSED:
                return TransactionStatus.REVERSED;
            case FLAGGED:
                return TransactionStatus.FLAGGED;
            default:
                return TransactionStatus.TRANSACTION_STATUS_UNSPECIFIED;
        }
    }
}
