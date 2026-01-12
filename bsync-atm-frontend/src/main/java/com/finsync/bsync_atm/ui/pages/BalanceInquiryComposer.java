package com.finsync.bsync_atm.ui.pages;

import org.zkoss.zk.ui.Component;
import org.zkoss.zk.ui.Executions;
import org.zkoss.zk.ui.event.Event;
import org.zkoss.zk.ui.select.annotation.Listen;
import org.zkoss.zk.ui.select.annotation.Wire;
import org.zkoss.zul.Label;
import org.zkoss.zul.Textbox;
import org.zkoss.zul.Vbox;

import com.finsync.bsync_atm.ui.util.AtmMessageBox;
import com.finsync.bsync_atm.ui.util.FormatUtil;
import com.finsync.bankingsystem.gateway.grpc.atm.BalanceRequest;
import com.finsync.bankingsystem.gateway.grpc.atm.BalanceResponse;

/**
 * Balance Inquiry page composer - displays account balance after PIN
 * verification.
 */
public class BalanceInquiryComposer extends TransactionComposer {
	private static final long serialVersionUID = 1L;

	@Wire
	private Textbox pinBox;

	@Wire
	private Vbox pinInputSection;

	@Wire
	private Vbox balanceDisplaySection;

	@Wire
	private Label availableBalanceLabel;

	@Wire
	private Label totalBalanceLabel;

	@Wire
	private Label holdAmountLabel;

	@Wire
	private Label accountTypeLabel;

	@Wire
	private Label accountNumberLabel;

	@Override
	public void doAfterComposeAuthenticated(Component comp) throws Exception {
		// Set initial numpad target
		setNumpadTarget("pinBox");
	}

	@Listen("onClick = #pinBox; onFocus = #pinBox")
	public void onPinBoxActivate(Event event) {
		setNumpadTarget("pinBox");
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

	@Listen("onClick = #checkBalanceBtn")
	public void onCheckBalance(Event event) {
		String pin = pinBox.getValue();

		// Validate PIN
		if (pin.isEmpty() || pin.length() != 4) {
			AtmMessageBox.showError("Please enter a valid 4-digit PIN", "Invalid PIN");
			return;
		}

		// Process balance inquiry
		fetchBalance(pin);
	}

	private void fetchBalance(String pin) {
		executeTransaction(() -> {
			try {
				// Encrypt PIN
				String encryptedPin = encryptPin(pin);

				// Create balance request
				BalanceRequest request = BalanceRequest.newBuilder()
						.setSessionToken(atmSessionManager.getSessionToken())
						.setEncryptedPin(encryptedPin)
						.build();

				// Call Gateway API
				BalanceResponse response = gatewayGrpcClient.getBalance(request);

				// Display balance information
				displayBalance(response);

				// Clear PIN
				pinBox.setValue("");

			} catch (Exception e) {
				throw new RuntimeException(e);
			}
		});
	}

	private void displayBalance(BalanceResponse response) {
		// Update balance labels
		if (availableBalanceLabel != null && response.hasAvailableBalance()) {
			double amount = response.getAvailableBalance().getValue();
			atmSessionManager.setCachedBalance(amount); // Cache the balance
			availableBalanceLabel.setValue(FormatUtil.formatAmount(amount));
		}

		if (totalBalanceLabel != null && response.hasTotalBalance()) {
			totalBalanceLabel.setValue(FormatUtil.formatAmount(response.getTotalBalance().getValue()));
		}

		if (holdAmountLabel != null && response.hasHoldAmount()) {
			holdAmountLabel.setValue("₹ " + String.format("%.2f", response.getHoldAmount().getValue()));
		}

		if (accountTypeLabel != null) {
			accountTypeLabel.setValue(response.getAccountType().name());
		}

		if (accountNumberLabel != null) {
			accountNumberLabel.setValue(response.getAccountNumber());
		}

		// Hide PIN input section and show balance display section
		if (pinInputSection != null) {
			pinInputSection.setVisible(false);
		}

		if (balanceDisplaySection != null) {
			balanceDisplaySection.setVisible(true);
		}
	}

	@Listen("onClick = #doneBtn")
	public void onDone(Event event) {
		Executions.sendRedirect("main-menu.zul");
	}

	@Listen("onClick = #backBtn")
	public void onBack(Event event) {
		Executions.sendRedirect("main-menu.zul");
	}
}
