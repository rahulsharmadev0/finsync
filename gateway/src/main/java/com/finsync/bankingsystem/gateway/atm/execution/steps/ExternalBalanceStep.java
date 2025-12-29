package com.finsync.bankingsystem.gateway.atm.execution.steps;

import com.finsync.bankingsystem.cardnetwork.grpc.BalanceInquiryResponse;
import com.finsync.bankingsystem.gateway.atm.dto.BalanceResponseDto;
import com.finsync.bankingsystem.gateway.atm.exception.AtmException;
import com.finsync.bankingsystem.gateway.core.executor.Result;
import com.finsync.bankingsystem.gateway.atm.execution.AtmExecutionContext;
import com.finsync.bankingsystem.gateway.core.executor.Step;
import com.finsync.bankingsystem.gateway.feature.card.CardNetworkClient;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Component;

import java.math.BigDecimal;
import java.util.UUID;

import com.finsync.bankingsystem.gateway.core.executor.FailureDetail;

@Slf4j
@Component
@RequiredArgsConstructor
public class ExternalBalanceStep implements Step<AtmExecutionContext, Void> {

    private final CardNetworkClient cardNetworkClient;

    @Override
    public Result<Void> execute(AtmExecutionContext context) {
        String cardNumber = (String) context.get("cardNumber");
        String encryptedPin = (String) context.get("encryptedPin"); // Provided by ATM
        String atmId = context.getAtmId();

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

            context.store("balanceResponse", response);

            log.info("External Balance Inquiry successful for card: ****{}",
                    cardNumber.substring(Math.max(0, cardNumber.length() - 4)));

            return Result.success(null);

        } catch (Exception e) {
            log.error("External Balance Inquiry failed", e);
            throw AtmException.TRANSACTION_FAILED.toException("External system error: " + e.getMessage());
        }
    }

    @Override
    public Result<Void> compensate(AtmExecutionContext context, Void outcome, FailureDetail failure) {
        // Read-only step
        return Result.success(null);
    }
}
