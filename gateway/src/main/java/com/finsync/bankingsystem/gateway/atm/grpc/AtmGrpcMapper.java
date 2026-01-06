package com.finsync.bankingsystem.gateway.atm.grpc;

import com.finsync.bankingsystem.gateway.atm.dto.*;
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

    public static AuthInitDto.AuthInitRequestDto toDto(AuthInitRequest grpcRequest) {
        if (grpcRequest == null)
            return null;
        return AuthInitDto.AuthInitRequestDto.builder()
                .atmId(grpcRequest.getAtmId())
                .cardNumber(grpcRequest.getCardNumber())
                .expiry(grpcRequest.getExpiry())
                .cvvHash(grpcRequest.getCvvHash())
                .build();
    }

    public static AuthInitResponse toGrpc(AuthInitDto.AuthInitResponseDto dtoResponse) {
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

    public static WithdrawDto.WithdrawRequestDto toWithdrawDto(WithdrawRequest grpcRequest, String atmId) {
        if (grpcRequest == null)
            return null;
        return WithdrawDto.WithdrawRequestDto.builder()
                .sessionToken(grpcRequest.getSessionToken())
                .atmId(atmId)
                .amount(grpcRequest.hasAmount() ? BigDecimal.valueOf(grpcRequest.getAmount().getValue()) : null)
                .encryptedPin(grpcRequest.getEncryptedPin())
                .build();
    }

    public static WithdrawResponse toWithdrawGrpc(WithdrawDto.WithdrawResponseDto dtoResponse) {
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

    public static DepositDto.DepositRequestDto toDepositDto(DepositRequest grpcRequest, String atmId) {
        if (grpcRequest == null)
            return null;
        return DepositDto.DepositRequestDto.builder()
                .sessionToken(grpcRequest.getSessionToken())
                .atmId(atmId)
                .amount(grpcRequest.hasAmount() ? BigDecimal.valueOf(grpcRequest.getAmount().getValue()) : null)
                .encryptedPin(grpcRequest.getEncryptedPin())
                .build();
    }

    public static DepositResponse toDepositGrpc(DepositDto.DepositResponseDto dtoResponse) {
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

    public static TransferDto.TransferRequestDto toTransferDto(TransferRequest grpcRequest, String atmId) {
        if (grpcRequest == null)
            return null;
        return TransferDto.TransferRequestDto.builder()
                .sessionToken(grpcRequest.getSessionToken())
                .atmId(atmId)
                .recipientAccountNumber(grpcRequest.getRecipientAccountNumber())
                .recipientBankIfsc(grpcRequest.getRecipientIfsc())
                .amount(grpcRequest.hasAmount() ? BigDecimal.valueOf(grpcRequest.getAmount().getValue()) : null)
                .currency("INR")
                .encryptedPin(grpcRequest.getEncryptedPin())
                .build();
    }

    public static TransferResponse toTransferGrpc(TransferDto.TransferResponseDto dtoResponse) {
        TransferResponse.Builder b = TransferResponse.newBuilder();
        if (dtoResponse == null)
            return b.build();
        b.setStatus(mapTransactionStatusEnum(dtoResponse.getStatus()));
        if (dtoResponse.getTransactionId() != null)
            b.setTransactionId(dtoResponse.getTransactionId());
        b.setTimestamp(System.currentTimeMillis());
        if (dtoResponse.getBalanceAfter() != null)
            b.setBalance(toAmount(dtoResponse.getBalanceAfter()));
        if (dtoResponse.getRecipientAccountNumber() != null)
            b.setRecipientAccount(dtoResponse.getRecipientAccountNumber());
        if (dtoResponse.getAmount() != null)
            b.setTransferredAmount(toAmount(dtoResponse.getAmount()));
        if (dtoResponse.getMessage() != null)
            b.setMessage(dtoResponse.getMessage());
        b.setSenderAccount("");
        return b.build();
    }

    // ======== Balance Mappings ========

    public static BalanceResponse toBalanceGrpc(BalanceResponseDto dtoResponse) {
        BalanceResponse.Builder b = BalanceResponse.newBuilder();
        if (dtoResponse == null)
            return b.build();
        if (dtoResponse.availableBalance() != null)
            b.setAvailableBalance(toAmount(dtoResponse.availableBalance()));
        if (dtoResponse.balance() != null)
            b.setTotalBalance(toAmount(dtoResponse.balance()));
        if (dtoResponse.holdAmount() != null)
            b.setHoldAmount(toAmount(dtoResponse.holdAmount()));
        b.setAccountType(mapAccountType(dtoResponse.accountType()));
        if (dtoResponse.accountNumber() != null)
            b.setAccountNumber(dtoResponse.accountNumber());
        return b.build();
    }

    // ======== PIN Change Mappings ========

    public static PinChangeDto.PinChangeRequestDto toPinChangeDto(PinChangeRequest grpcRequest, String atmId) {
        if (grpcRequest == null)
            return null;
        return PinChangeDto.PinChangeRequestDto.builder()
                .sessionToken(grpcRequest.getSessionToken())
                .atmId(atmId)
                .encryptedOldPin(grpcRequest.getEncryptedOldPin())
                .encryptedNewPin(grpcRequest.getEncryptedNewPin())
                .build();
    }

    public static PinChangeResponse toPinChangeGrpc(PinChangeDto.PinChangeResponseDto dtoResponse) {
        PinChangeResponse.Builder b = PinChangeResponse.newBuilder();
        if (dtoResponse == null)
            return b.build();
        b.setStatus(mapTransactionStatus(dtoResponse.status()));
        if (dtoResponse.message() != null)
            b.setMessage(dtoResponse.message());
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

    public static AccountType mapAccountType(String accountType) {
        if (accountType == null)
            return AccountType.ACCOUNT_TYPE_UNSPECIFIED;
        return switch (accountType.toUpperCase()) {
            case "SAVINGS" -> AccountType.SAVINGS;
            case "CURRENT" -> AccountType.CURRENT;
            case "SALARY" -> AccountType.SALARY;
            default -> AccountType.ACCOUNT_TYPE_UNSPECIFIED;
        };
    }

    public static CardType mapCardType(String cardType) {
        if (cardType == null)
            return CardType.CARD_TYPE_UNSPECIFIED;
        return switch (cardType.toUpperCase()) {
            case "CREDIT" -> CardType.CREDIT;
            case "DEBIT" -> CardType.DEBIT;
            default -> CardType.CARD_TYPE_UNSPECIFIED;
        };
    }

    public static CardStatus mapCardStatus(String cardStatus) {
        if (cardStatus == null)
            return CardStatus.CARD_STATUS_UNSPECIFIED;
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

    public static TransactionStatus mapTransactionStatus(String status) {
        if (status == null)
            return TransactionStatus.TRANSACTION_STATUS_UNSPECIFIED;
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

    public static TransactionStatus mapTransactionStatusEnum(
            com.finsync.bankingsystem.gateway.domain.entity.Transaction.TransactionStatus status) {
        if (status == null)
            return TransactionStatus.TRANSACTION_STATUS_UNSPECIFIED;
        return switch (status) {
            case PENDING -> TransactionStatus.PENDING;
            case APPROVED -> TransactionStatus.APPROVED;
            case DECLINED -> TransactionStatus.DECLINED;
            case FAILED -> TransactionStatus.FAILED;
            case REVERSED -> TransactionStatus.REVERSED;
            case FLAGGED -> TransactionStatus.FLAGGED;
            default -> TransactionStatus.TRANSACTION_STATUS_UNSPECIFIED;
        };
    }

    // ======== Mini Statement Mappings ========

    public static MiniStatementDto.RequestDto toMiniStatementDto(MiniStatementRequest grpcRequest, String atmId) {
        if (grpcRequest == null)
            return null;
        return MiniStatementDto.RequestDto.builder()
                .sessionToken(grpcRequest.getSessionToken())
                .atmId(atmId)
                .encryptedPin(grpcRequest.getEncryptedPin())
                .daysAgo(grpcRequest.getDaysAgo())
                .build();
    }

    public static MiniStatementResponse toMiniStatementGrpc(MiniStatementDto.ResponseDto dtoResponse) {
        MiniStatementResponse.Builder b = MiniStatementResponse.newBuilder();
        if (dtoResponse == null)
            return b.build();

        b.setStatus(dtoResponse.isSuccess() ? TransactionStatus.APPROVED : TransactionStatus.FAILED);
        if (dtoResponse.getMessage() != null)
            b.setMessage(dtoResponse.getMessage());

        if (dtoResponse.getTransactions() != null) {
            for (MiniStatementDto.TransactionItemDto item : dtoResponse.getTransactions()) {
                b.addTransactions(toMiniStatementTransaction(item));
            }
        }
        return b.build();
    }

    private static MiniStatementTransaction toMiniStatementTransaction(MiniStatementDto.TransactionItemDto item) {
        if (item == null)
            return MiniStatementTransaction.getDefaultInstance();

        MiniStatementTransaction.Builder b = MiniStatementTransaction.newBuilder();
        if (item.getDate() != null)
            b.setDate(item.getDate());
        if (item.getNarration() != null)
            b.setNarration(item.getNarration());
        if (item.getReferenceNumber() != null)
            b.setReferenceNumber(item.getReferenceNumber());
        if (item.getTransactionType() != null)
            b.setTransactionType(item.getTransactionType());

        if (item.getAmount() != null)
            b.setAmount(toAmount(item.getAmount()));
        if (item.getBalance() != null)
            b.setBalance(toAmount(item.getBalance()));

        return b.build();
    }
}
