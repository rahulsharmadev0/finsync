package com.finsync.bankingsystem.gateway.atm.execution.steps;

import com.finsync.bankingsystem.gateway.atm.execution.AtmExecutionContext;
import com.finsync.bankingsystem.gateway.atm.service.AtmAuthService;
import com.finsync.bankingsystem.gateway.core.executor.FailureDetail;
import com.finsync.bankingsystem.gateway.core.executor.Result;
import com.finsync.bankingsystem.gateway.core.executor.Step;
import com.finsync.bankingsystem.gateway.domain.entity.AtmSession;
import com.finsync.bankingsystem.gateway.domain.entity.Card;
import com.finsync.bankingsystem.gateway.domain.repository.CardRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Component;

/**
 * Step that validates the ATM session and PIN, and populates the context with
 * session-related data. This step centralizes the session validation logic
 * that was previously duplicated across all service methods (GAP-002 fix).
 * 
 * <p>
 * Returns the validated AtmSession (GAP-004 fix: typed return value).
 * </p>
 */
@Slf4j
@Component
@RequiredArgsConstructor
public class SessionValidationStep implements Step<AtmExecutionContext, AtmSession> {

    private final AtmAuthService authService;
    private final CardRepository cardRepository;

    @Override
    public Result<AtmSession> execute(AtmExecutionContext ctx) {
        log.debug("Validating session for ATM: {}", ctx.getAtmId());

        try {
            // Validate session with PIN
            AtmSession session = authService.validateSessionWithPin(
                    ctx.getSessionToken(),
                    ctx.getAtmId(),
                    ctx.getEncryptedPin());

            // Populate typed context fields
            ctx.setSession(session);

            // Determine route
            boolean isCardExternal = Boolean.TRUE.equals(session.getIsExternalCard());
            if (!isCardExternal) {
                // For internal cards, lookup account ID
                Card card = cardRepository.findByCardNumber(session.getCardNumber())
                        .orElseThrow(() -> new RuntimeException(
                                "Card not found for number: " + maskCardNumber(session.getCardNumber())));
                ctx.setAccountId(card.getAccountId());
            }

            log.info("Session validated: cardNumber={}, external={}",
                    maskCardNumber(session.getCardNumber()), isCardExternal);

            return Result.success(session);

        } catch (Exception e) {
            log.error("Session validation failed: {}", e.getMessage());
            return Result.failure(e);
        }
    }

    @Override
    public Result<Void> compensate(AtmExecutionContext ctx, AtmSession outcome, FailureDetail failure) {
        // No compensation needed for session validation
        return Result.success(null);
    }

    private String maskCardNumber(String cardNumber) {
        if (cardNumber == null || cardNumber.length() < 8) {
            return "****";
        }
        return cardNumber.substring(0, 4) + "****" + cardNumber.substring(cardNumber.length() - 4);
    }
}
