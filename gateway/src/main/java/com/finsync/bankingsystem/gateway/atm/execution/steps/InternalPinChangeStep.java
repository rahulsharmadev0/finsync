package com.finsync.bankingsystem.gateway.atm.execution.steps;

import com.finsync.bankingsystem.gateway.core.executor.Result;
import com.finsync.bankingsystem.gateway.atm.execution.AtmExecutionContext;
import com.finsync.bankingsystem.gateway.core.executor.Step;
import com.finsync.bankingsystem.gateway.feature.card.CardService;
import com.finsync.bankingsystem.gateway.atm.dto.PinChangeDto.PinChangeResponseDto;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Component;

import com.finsync.bankingsystem.gateway.core.executor.FailureDetail;

@Slf4j
@Component
@RequiredArgsConstructor
public class InternalPinChangeStep implements Step<AtmExecutionContext, Void> {

    private final CardService cardService;

    @Override
    public Result<Void> execute(AtmExecutionContext context) {
        String cardNumber = (String) context.get("cardNumber");
        String encryptedOldPin = (String) context.get("encryptedOldPin");
        String encryptedNewPin = (String) context.get("encryptedNewPin");
        String atmId = context.getAtmId();

        // Perform the PIN change
        cardService.changePin(cardNumber, encryptedOldPin, encryptedNewPin, atmId);

        // Prepare Response
        PinChangeResponseDto response = new PinChangeResponseDto("SUCCESS", "PIN changed successfully");

        context.store("pinChangeResponse", response);

        log.info("Internal PIN change successful for card: ****{}",
                cardNumber.substring(Math.max(0, cardNumber.length() - 4)));
        return Result.success(null);
    }

    @Override
    public Result<Void> compensate(AtmExecutionContext context, Void outcome, FailureDetail failure) {
        // PIN change is tough to compensate automatically without knowing the new PIN
        // or resetting.
        // Usually, manual intervention or user notification.
        // For this scope, log warning.
        log.warn("Compensation triggered for PIN change, but it is irreversible automatically. Manual check required.");
        return Result.success(null);
    }
}
