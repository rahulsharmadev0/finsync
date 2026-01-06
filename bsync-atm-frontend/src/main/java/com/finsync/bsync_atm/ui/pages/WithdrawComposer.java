package com.finsync.bsync_atm.ui.pages;

import java.util.UUID;

import org.zkoss.zk.ui.select.annotation.WireVariable;
import org.zkoss.zk.ui.Component;
import org.zkoss.zk.ui.Executions;
import org.zkoss.zk.ui.event.Event;
import org.zkoss.zk.ui.select.annotation.Listen;
import org.zkoss.zk.ui.select.annotation.Wire;
import org.zkoss.zul.Textbox;

import com.finsync.bsync_atm.logic.exception.AuthenticationException;
import com.finsync.bsync_atm.logic.exception.NetworkException;
import com.finsync.bsync_atm.logic.service.PinEncryptionService;
import com.finsync.bsync_atm.ui.util.AtmMessageBox;
import com.finsync.bankingsystem.gateway.grpc.atm.Amount;
import com.finsync.bankingsystem.gateway.grpc.atm.TransactionStatus;
import com.finsync.bankingsystem.gateway.grpc.atm.WithdrawRequest;
import com.finsync.bankingsystem.gateway.grpc.atm.WithdrawResponse;
import com.finsync.bsync_atm.ui.util.FormatUtil;

/**
 * Withdrawal page composer - handles cash withdrawal operations.
 */
public class WithdrawComposer extends BaseComposer<Component> {
	private static final long serialVersionUID = 1L;

	@Wire
	private Textbox amountBox;

	@Wire
	private Textbox pinBox;

	@WireVariable
	private PinEncryptionService pinEncryptionService;

	@WireVariable
	private com.finsync.bsync_atm.logic.service.ICashInventoryManager cashInventoryManager;

	@Wire
	private com.finsync.bsync_atm.ui.macros.Numpad mainNumpad;

	protected void setNumpadTarget(String targetId) {
		if (mainNumpad != null) {
			mainNumpad.setDynamicProperty("targetId", targetId);
		}
	}

	@Override
	protected void doAfterComposeAuthenticated(Component comp) throws Exception {
		// Set initial numpad target
		setNumpadTarget("amountBox");

		// Ensure cash inventory is initialized
		if (cashInventoryManager != null) {
			cashInventoryManager.initialize();
		}
	}

	@Listen("onClick = #amountBox; onFocus = #amountBox")
	public void onAmountBoxActivate(Event event) {
		setNumpadTarget("amountBox");
	}

	@Listen("onClick = #pinBox; onFocus = #pinBox")
	public void onPinBoxActivate(Event event) {
		setNumpadTarget("pinBox");
	}

	@Listen("onNumpadInput = #amountBox; onChange = #amountBox")
	public void onAmountInput(Event event) {
		String value = amountBox.getValue();
		// Remove existing commas and non-digits
		String digitsOnly = value.replaceAll("[^0-9]", "");

		if (digitsOnly.isEmpty()) {
			amountBox.setValue("");
			return;
		}

		try {
			// Parse as long (ATM withdrawals are usually integers)
			long amount = Long.parseLong(digitsOnly);
			amountBox.setValue(FormatUtil.formatAmount(amount));
		} catch (NumberFormatException e) {
			amountBox.setValue(digitsOnly);
		}
	}

	@Listen("onNumpadInput = #pinBox")
	public void onPinInput(Event event) {
		String value = pinBox.getValue();
		String digitsOnly = value.replaceAll("[^0-9]", "");
		if (digitsOnly.length() > 4) {
			digitsOnly = digitsOnly.substring(0, 4);
		}
		pinBox.setValue(digitsOnly);
	}

	@Listen("onClick = #withdrawBtn")
	public void onWithdraw(Event event) {
		String amountStr = amountBox.getValue();
		String pin = pinBox.getValue();

		// Validate inputs
		if (amountStr.isEmpty()) {
			AtmMessageBox.showError("Please enter withdrawal amount", "Invalid Input");
			return;
		}

		if (pin.isEmpty() || pin.length() != 4) {
			AtmMessageBox.showError("Please enter a valid 4-digit PIN", "Invalid PIN");
			return;
		}

		try {
			String cleanAmount = amountStr.replaceAll(",", "");
			double amount = Double.parseDouble(cleanAmount); // Use cleanAmount

			if (amount <= 0) {
				AtmMessageBox.showError("Amount must be greater than zero", "Invalid Amount");
				return;
			}

			if (amount % 100 != 0) {
				AtmMessageBox.showError("Amount must be in multiples of ₹100", "Invalid Amount");
				return;
			}

			// Confirm withdrawal
			AtmMessageBox.showConfirm(
					"Withdraw ₹" + String.format("%.2f", amount) + "?",
					"Confirm Withdrawal",
					evt -> {
						if (AtmMessageBox.ON_YES.equals(evt.getName())) {
							processWithdrawal(amount, pin);
						}
					});

		} catch (NumberFormatException e) {
			AtmMessageBox.showError("Invalid amount format", "Error");
		}
	}

	private void processWithdrawal(double amount, String pin) {
		try {
			// =========================================================================
			// PHASE 1: PRE-VALIDATION (Physical Cash Check)
			// =========================================================================
			java.math.BigDecimal amountBd = java.math.BigDecimal.valueOf(amount);

			// 1. Check if ATM has enough total cash and correct denominations
			if (!cashInventoryManager.canDispense(amountBd)) {
				// Try to get breakdown to see if it's a denomination mismatch or total mismatch
				java.util.Map<Integer, Integer> breakdown = cashInventoryManager.calculateNoteBreakdown(amountBd);

				String errorMsg;
				if (cashInventoryManager.getTotalCash().compareTo(amountBd) < 0) {
					errorMsg = "ATM temporarily out of cash or insufficient funds.";
				} else if (breakdown == null || breakdown.isEmpty()) {
					errorMsg = "Cannot dispense exact amount with available note denominations.";
				} else {
					errorMsg = "ATM cannot process this withdrawal amount.";
				}

				AtmMessageBox.showError(errorMsg, "Transaction Declined");
				return;
			}

			// Calculate final breakdown to be used after approval
			java.util.Map<Integer, Integer> noteBreakdown = cashInventoryManager.calculateNoteBreakdown(amountBd);
			if (noteBreakdown == null) {
				AtmMessageBox.showError("Unexpected cash allocation error.", "Error");
				return;
			}

			// =========================================================================
			// PHASE 2: EXECUTION (Gateway Call)
			// =========================================================================

			// Encrypt PIN
			String encryptedPin = pinEncryptionService.encryptPin(pin);

			// Create withdrawal request
			WithdrawRequest request = WithdrawRequest.newBuilder()
					.setSessionToken(atmSessionManager.getSessionToken())
					.setAmount(Amount.newBuilder()
							.setValue(amount)
							.setCurrency("INR")
							.build())
					.setEncryptedPin(encryptedPin)
					.setIdempotencyKey(UUID.randomUUID().toString())
					.build();

			// Call Gateway API
			WithdrawResponse response = gatewayGrpcClient.withdraw(request);

			// =========================================================================
			// PHASE 3: POST-TRANSACTION (Inventory Update)
			// =========================================================================

			// Check transaction status
			if (response.getStatus() == TransactionStatus.APPROVED) {
				// SUCCESS: Dispense notes (Update ATM DB)
				try {
					cashInventoryManager.dispenseNotes(noteBreakdown, response.getTransactionId());
				} catch (Exception e) {
					// CRITICAL: Transaction approved but dispense failed.
					// In real world, this would trigger a reversal.
					// For now, we log it and show error, but money is already deducted.
					com.finsync.bsync_atm.ui.util.AtmMessageBox.showError(
							"Transaction Approved but Dispense Failed! Contact Support.\nRef: "
									+ response.getTransactionId(),
							"CRITICAL ERROR");
					e.printStackTrace();
					return;
				}

				// Store transaction details in session for receipt
				atmSessionManager.setLastTransaction(response);

				// Update cached balance
				if (response.hasBalance()) {
					atmSessionManager.setCachedBalance(response.getBalance().getValue());
				}

				// Clear sensitive data
				pinBox.setValue("");
				amountBox.setValue("");

				// Redirect to receipt page
				Executions.sendRedirect("receipt.zul");
			} else {
				AtmMessageBox.showError(
						"Withdrawal failed: " + response.getStatus().name(),
						"Transaction Failed");
			}

		} catch (AuthenticationException e) {
			AtmMessageBox.showError("Authentication failed: " + e.getMessage(), "Error");
		} catch (NetworkException e) {
			AtmMessageBox.showError("Network error: " + e.getMessage(), "Error");
		} catch (Exception e) {
			AtmMessageBox.showError("Error processing withdrawal: " + e.getMessage(), "Error");
			e.printStackTrace();
		}
	}

	@Listen("onClick = #backBtn")
	public void onBack(Event event) {
		Executions.sendRedirect("main-menu.zul");
	}
}
