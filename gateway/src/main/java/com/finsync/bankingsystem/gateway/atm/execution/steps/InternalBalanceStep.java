package com.finsync.bankingsystem.gateway.atm.execution.steps;

import com.finsync.bankingsystem.gateway.domain.entity.Account;
import com.finsync.bankingsystem.gateway.domain.entity.Card;
import com.finsync.bankingsystem.gateway.domain.repository.AccountRepository;
import com.finsync.bankingsystem.gateway.domain.repository.CardRepository;
import com.finsync.bankingsystem.gateway.core.executor.Result;
import com.finsync.bankingsystem.gateway.atm.execution.AtmExecutionContext;
import com.finsync.bankingsystem.gateway.core.executor.Step;
import com.finsync.bankingsystem.gateway.atm.dto.BalanceResponseDto;
import com.finsync.bankingsystem.gateway.feature.account.AccountException;
import com.finsync.bankingsystem.gateway.feature.card.CardException;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Component;

import java.math.BigDecimal;

import com.finsync.bankingsystem.gateway.core.executor.FailureDetail;

@Slf4j
@Component
@RequiredArgsConstructor
public class InternalBalanceStep implements Step<AtmExecutionContext, Void> {

    private final AccountRepository accountRepository;
    private final CardRepository cardRepository;

    @Override
    public Result<Void> execute(AtmExecutionContext context) {
        String cardNumber = (String) context.get("cardNumber");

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

        BalanceResponseDto response = new BalanceResponseDto(
                account.getAccountNumber(),
                account.getAccountType().name(),
                account.getBalance(),
                account.getHoldAmount(),
                availableBalance,
                account.getCurrency());

        context.store("balanceResponse", response);

        log.info("Internal Balance Inquiry successful for card: ****{}",
                cardNumber.substring(Math.max(0, cardNumber.length() - 4)));

        return Result.success(null);
    }

    @Override
    public Result<Void> compensate(AtmExecutionContext context, Void outcome, FailureDetail failure) {
        // Read-only step
        return Result.success(null);
    }
}
