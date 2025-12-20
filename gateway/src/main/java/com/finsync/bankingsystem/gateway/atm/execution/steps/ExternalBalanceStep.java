package com.finsync.bankingsystem.gateway.atm.execution.steps;

import com.finsync.bankingsystem.cardnetwork.grpc.BalanceInquiryResponse;
import com.finsync.bankingsystem.gateway.atm.dto.BalanceResponseDto;
import com.finsync.bankingsystem.gateway.atm.exception.AtmException;
import com.finsync.bankingsystem.gateway.atm.execution.Result;
import com.finsync.bankingsystem.gateway.atm.execution.TransactionContext;
import com.finsync.bankingsystem.gateway.atm.execution.TransactionStep;
import com.finsync.bankingsystem.gateway.feature.card.CardNetworkClient;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Component;

import java.math.BigDecimal;
import java.util.UUID;

import com.finsync.bankingsystem.gateway.atm.execution.FailureDetail;

@Slf4j
@Component
@RequiredArgsConstructor
public class ExternalBalanceStep implements TransactionStep<TransactionContext, Void> {

    private final CardNetworkClient cardNetworkClient;

    @Override
    public Result<Void> execute(TransactionContext context) {
        String cardNumber = (String) context.getData("cardNumber");
        String encryptedPin = (String) context.getData("encryptedPin"); // Provided by ATM
        String atmId = context.atmId();

        // Generate Request ID for Network Call (or could reuse txnId)
        String requestId = UUID.randomUUID().toString();

        try {
            BalanceInquiryResponse networkResponse = cardNetworkClient.processBalanceInquiry(
                    cardNumber,
                    encryptedPin,
                    atmId,
                    requestId);

            if (!networkResponse.getSuccess()) {
                throw AtmException.TRANSACTION_FAILED.toException(
                        "Card network error: " + networkResponse.getResponseMessage());
            }

            BalanceResponseDto response = new BalanceResponseDto(
                    networkResponse.getAccountNumber(),
                    networkResponse.getAccountType(),
                    BigDecimal.valueOf(networkResponse.getTotalBalance().getValue()),
                    BigDecimal.valueOf(networkResponse.getHoldAmount().getValue()),
                    BigDecimal.valueOf(networkResponse.getAvailableBalance().getValue()),
                    networkResponse.getAvailableBalance().getCurrency());

            context.putData("balanceResponse", response);

            log.info("External Balance Inquiry successful for card: ****{}",
                    cardNumber.substring(Math.max(0, cardNumber.length() - 4)));

            return Result.success(null);

        } catch (Exception e) {
            log.error("External Balance Inquiry failed", e);
            throw AtmException.TRANSACTION_FAILED.toException("External system error: " + e.getMessage());
        }
    }

    @Override
    public Result<Void> compensate(TransactionContext context, Void outcome, FailureDetail failure) {
        // Read-only step
        return Result.success(null);
    }
}
