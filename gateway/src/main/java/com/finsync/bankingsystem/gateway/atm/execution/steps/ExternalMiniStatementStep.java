package com.finsync.bankingsystem.gateway.atm.execution.steps;

import com.finsync.bankingsystem.cardnetwork.grpc.MiniStatementTransaction;
import com.finsync.bankingsystem.gateway.atm.dto.MiniStatementDto;
import com.finsync.bankingsystem.gateway.core.executor.Result;
import com.finsync.bankingsystem.gateway.atm.execution.AtmExecutionContext;
import com.finsync.bankingsystem.gateway.core.executor.Step;
import com.finsync.bankingsystem.gateway.feature.card.CardNetworkClient;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Component;

import java.math.BigDecimal;
import java.util.List;
import java.util.stream.Collectors;

@Slf4j
@Component
@RequiredArgsConstructor
public class ExternalMiniStatementStep implements Step<AtmExecutionContext, Void> {

    private final CardNetworkClient cardNetworkClient;

    @Override
    public Result<Void> execute(AtmExecutionContext context) {
        log.debug("Executing ExternalMiniStatementStep for context: {}", context.getExecutionId());

        try {
            String cardNumber = (String) context.get("cardNumber");
            String encryptedPin = (String) context.get("encryptedPin");
            String atmId = context.getAtmId();

            var grpcResponse = cardNetworkClient.getMiniStatement(cardNumber, encryptedPin, atmId);

            if (!grpcResponse.getSuccess()) {
                return Result.failure(new RuntimeException(grpcResponse.getResponseMessage()));
            }

            List<MiniStatementDto.TransactionItemDto> items = grpcResponse.getTransactionsList().stream()
                    .map(this::mapToDto)
                    .collect(Collectors.toList());

            MiniStatementDto.ResponseDto response = MiniStatementDto.ResponseDto.builder()
                    .requestId(grpcResponse.getRequestId())
                    .success(true)
                    .message(grpcResponse.getResponseMessage())
                    .transactions(items)
                    .build();

            context.store("miniStatementResponse", response);
            return Result.success(null);

        } catch (Exception e) {
            log.error("Error fetching external mini statement", e);
            return Result.failure(e);
        }
    }

    private MiniStatementDto.TransactionItemDto mapToDto(MiniStatementTransaction grpcTxn) {
        BigDecimal amount = BigDecimal.valueOf(grpcTxn.getAmount().getValue());
        BigDecimal balance = BigDecimal.valueOf(grpcTxn.getBalance().getValue());

        return MiniStatementDto.TransactionItemDto.builder()
                .date(grpcTxn.getDate())
                .narration(grpcTxn.getNarration())
                .referenceNumber(grpcTxn.getReferenceNumber())
                .transactionType(grpcTxn.getTransactionType())
                .amount(amount)
                .balance(balance)
                .build();
    }
}
