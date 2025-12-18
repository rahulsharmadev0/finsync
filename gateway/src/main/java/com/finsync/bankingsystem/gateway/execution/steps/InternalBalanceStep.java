package com.finsync.bankingsystem.gateway.execution.steps;

import com.finsync.bankingsystem.gateway.domain.model.Account;
import com.finsync.bankingsystem.gateway.domain.model.Card;
import com.finsync.bankingsystem.gateway.domain.repository.AccountRepository;
import com.finsync.bankingsystem.gateway.domain.repository.CardRepository;
import com.finsync.bankingsystem.gateway.execution.Result;
import com.finsync.bankingsystem.gateway.execution.TransactionContext;
import com.finsync.bankingsystem.gateway.execution.TransactionStep;
import com.finsync.bankingsystem.gateway.dto.BalanceResponseDto;
import com.finsync.bankingsystem.gateway.exception.AccountException;
import com.finsync.bankingsystem.gateway.exception.CardException;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Component;

import java.math.BigDecimal;

import com.finsync.bankingsystem.gateway.execution.FailureDetail;

@Slf4j
@Component
@RequiredArgsConstructor
public class InternalBalanceStep implements TransactionStep<TransactionContext, Void> {

    private final AccountRepository accountRepository;
    private final CardRepository cardRepository;

    @Override
    public Result<Void> execute(TransactionContext context) {
        String cardNumber = (String) context.getData("cardNumber");

        if (cardNumber == null) {
            throw new RuntimeException("Card number not found in context");
        }

        // Resolving Account
        String accountId = cardRepository.findByCardNumber(cardNumber)
                .map(Card::getAccountId)
                .orElseThrow(() -> CardException.CARD_NOT_FOUND.toException());

        Account account = accountRepository.findById(accountId)
                .orElseThrow(() -> AccountException.ACCOUNT_NOT_FOUND.toException());

        BigDecimal availableBalance = account.getBalance().subtract(account.getHoldAmount());

        BalanceResponseDto response = BalanceResponseDto.builder()
                .accountNumber(account.getAccountNumber())
                .accountType(account.getAccountType().name())
                .balance(account.getBalance())
                .holdAmount(account.getHoldAmount())
                .availableBalance(availableBalance)
                .currency(account.getCurrency())
                .build();

        context.putData("balanceResponse", response);

        log.info("Internal Balance Inquiry successful for card: ****{}",
                cardNumber.substring(Math.max(0, cardNumber.length() - 4)));

        return Result.success(null);
    }

    @Override
    public Result<Void> compensate(TransactionContext context, Void outcome, FailureDetail failure) {
        // Read-only step
        return Result.success(null);
    }
}
