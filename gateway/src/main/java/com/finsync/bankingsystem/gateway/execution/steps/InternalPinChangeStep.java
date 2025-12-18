package com.finsync.bankingsystem.gateway.execution.steps;

import com.finsync.bankingsystem.gateway.execution.Result;
import com.finsync.bankingsystem.gateway.execution.TransactionContext;
import com.finsync.bankingsystem.gateway.execution.TransactionStep;
import com.finsync.bankingsystem.gateway.service.CardService;
import com.finsync.bankingsystem.gateway.dto.PinChangeDto.PinChangeResponseDto;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Component;

import com.finsync.bankingsystem.gateway.execution.FailureDetail;

@Slf4j
@Component
@RequiredArgsConstructor
public class InternalPinChangeStep implements TransactionStep<TransactionContext, Void> {

    private final CardService cardService;

    @Override
    public Result<Void> execute(TransactionContext context) {
        String cardNumber = (String) context.getData("cardNumber");
        String encryptedOldPin = (String) context.getData("encryptedOldPin");
        String encryptedNewPin = (String) context.getData("encryptedNewPin");
        String atmId = context.atmId();

        // Perform the PIN change
        cardService.changePin(cardNumber, encryptedOldPin, encryptedNewPin, atmId);

        // Prepare Response
        PinChangeResponseDto response = PinChangeResponseDto.builder()
                .status("SUCCESS")
                .message("PIN changed successfully")
                .build();

        context.putData("pinChangeResponse", response);

        log.info("Internal PIN change successful for card: ****{}",
                cardNumber.substring(Math.max(0, cardNumber.length() - 4)));
        return Result.success(null);
    }

    @Override
    public Result<Void> compensate(TransactionContext context, Void outcome, FailureDetail failure) {
        // PIN change is tough to compensate automatically without knowing the new PIN
        // or resetting.
        // Usually, manual intervention or user notification.
        // For this scope, log warning.
        log.warn("Compensation triggered for PIN change, but it is irreversible automatically. Manual check required.");
        return Result.success(null);
    }
}
