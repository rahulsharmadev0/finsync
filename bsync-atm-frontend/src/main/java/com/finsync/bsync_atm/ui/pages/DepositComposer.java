package com.finsync.bsync_atm.ui.pages;

import java.util.UUID;

import org.zkoss.zk.ui.Component;
import org.zkoss.zk.ui.Executions;
import org.zkoss.zk.ui.event.Event;
import org.zkoss.zk.ui.select.annotation.Listen;
import org.zkoss.zk.ui.select.annotation.Wire;
import org.zkoss.zul.Textbox;

import com.finsync.bsync_atm.ui.util.AtmMessageBox;
import com.finsync.bankingsystem.gateway.grpc.atm.Amount;
import com.finsync.bankingsystem.gateway.grpc.atm.DepositRequest;
import com.finsync.bankingsystem.gateway.grpc.atm.DepositResponse;
import com.finsync.bankingsystem.gateway.grpc.atm.TransactionStatus;
import com.finsync.bsync_atm.ui.util.FormatUtil;

/**
 * Deposit page composer - handles cash deposit operations.
 */
public class DepositComposer extends TransactionComposer {
	private static final long serialVersionUID = 1L;

	@Wire
	private Textbox amountBox;

	@Wire
	private Textbox pinBox;

	@Override
	protected void doAfterComposeAuthenticated(Component comp) throws Exception {
		// Set initial numpad target
		setNumpadTarget("amountBox");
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
		String digitsOnly = FormatUtil.cleanDigits(value);

		if (digitsOnly.isEmpty()) {
			amountBox.setValue("");
			return;
		}

		try {
			// Parse as long
			long amount = Long.parseLong(digitsOnly);
			amountBox.setValue(FormatUtil.formatAmount(amount));
		} catch (NumberFormatException e) {
			amountBox.setValue(digitsOnly);
		}
	}

	@Listen("onNumpadInput = #pinBox")
	public void onPinInput(Event event) {
		String value = pinBox.getValue();
		String digitsOnly = FormatUtil.cleanDigits(value);
		if (digitsOnly.length() > 4) {
			digitsOnly = digitsOnly.substring(0, 4);
		}
		pinBox.setValue(digitsOnly);
	}

	@Listen("onClick = #depositBtn")
	public void onDeposit(Event event) {
		String amountStr = amountBox.getValue();
		String pin = pinBox.getValue();

		// Validate inputs
		if (amountStr.isEmpty()) {
			AtmMessageBox.showError("Please enter deposit amount", "Invalid Input");
			return;
		}

		if (pin.isEmpty() || pin.length() != 4) {
			AtmMessageBox.showError("Please enter a valid 4-digit PIN", "Invalid PIN");
			return;
		}

		try {
			double amount = FormatUtil.parseAmount(amountStr);

			if (amount <= 0) {
				AtmMessageBox.showError("Amount must be greater than zero", "Invalid Amount");
				return;
			}

			// Confirm deposit
			AtmMessageBox.showConfirm(
					"Deposit ₹" + FormatUtil.formatAmount(amount) + "?",
					"Confirm Deposit",
					evt -> {
						if (AtmMessageBox.ON_YES.equals(evt.getName())) {
							processDeposit(amount, pin);
						}
					});

		} catch (NumberFormatException e) {
			AtmMessageBox.showError("Invalid amount format", "Error");
		}
	}

	private void processDeposit(double amount, String pin) {
		executeTransaction(() -> {
			try {
				// Encrypt PIN
				String encryptedPin = encryptPin(pin);

				// Create deposit request
				DepositRequest request = DepositRequest.newBuilder()
						.setSessionToken(atmSessionManager.getSessionToken())
						.setAmount(Amount.newBuilder()
								.setValue(amount)
								.setCurrency("INR")
								.build())
						.setEncryptedPin(encryptedPin)
						.setIdempotencyKey(UUID.randomUUID().toString())
						.build();

				// Call Gateway API
				DepositResponse response = gatewayGrpcClient.deposit(request);

				// Check transaction status
				if (response.getStatus() == TransactionStatus.APPROVED) {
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
							"Deposit failed: " + response.getStatus().name(),
							"Transaction Failed");
				}
			} catch (Exception e) {
				throw new RuntimeException(e);
			}
		});
	}

	@Listen("onClick = #backBtn")
	public void onBack(Event event) {
		Executions.sendRedirect("main-menu.zul");
	}
}
