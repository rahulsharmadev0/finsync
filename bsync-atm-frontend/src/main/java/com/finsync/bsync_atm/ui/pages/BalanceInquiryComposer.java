package com.finsync.bsync_atm.ui.pages;

import org.springframework.beans.factory.annotation.Autowired;
import org.zkoss.zk.ui.Component;
import org.zkoss.zk.ui.Executions;
import org.zkoss.zk.ui.event.Event;
import org.zkoss.zk.ui.select.SelectorComposer;
import org.zkoss.zk.ui.select.annotation.Listen;
import org.zkoss.zk.ui.select.annotation.Wire;
import org.zkoss.zk.ui.select.annotation.VariableResolver;
import org.zkoss.zk.ui.select.annotation.WireVariable;
import org.zkoss.zkplus.spring.DelegatingVariableResolver;
import org.zkoss.zul.Label;
import org.zkoss.zul.Textbox;
import org.zkoss.zul.Vbox;

import com.finsync.bsync_atm.logic.exception.AuthenticationException;
import com.finsync.bsync_atm.logic.exception.NetworkException;
import com.finsync.bsync_atm.logic.service.IAtmSessionManager;
import com.finsync.bsync_atm.logic.service.GatewayGrpcClient;
import com.finsync.bsync_atm.logic.service.PinEncryptionService;
import com.finsync.bsync_atm.ui.macros.Numpad;
import com.finsync.bsync_atm.ui.util.AtmMessageBox;
import com.finsync.bsync_atm.ui.util.FormatUtil;
import com.finsync.bankingsystem.gateway.grpc.atm.BalanceRequest;
import com.finsync.bankingsystem.gateway.grpc.atm.BalanceResponse;

/**
 * Balance Inquiry page composer - displays account balance after PIN
 * verification.
 */
@VariableResolver(DelegatingVariableResolver.class)
public class BalanceInquiryComposer extends SelectorComposer<Component> {
	private static final long serialVersionUID = 1L;

	@Wire
	private Textbox pinBox;

	@Wire
	private Numpad mainNumpad;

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

	@WireVariable
	private IAtmSessionManager atmSessionManager;

	@WireVariable
	private GatewayGrpcClient gatewayGrpcClient;

	@WireVariable
	private PinEncryptionService pinEncryptionService;

	@Override
	public void doAfterCompose(Component comp) throws Exception {
		super.doAfterCompose(comp);

		// Check authentication
		if (!atmSessionManager.isAuthenticated()) {
			Executions.sendRedirect("virtual-card-login.zul");
			return;
		}

		// Set initial numpad target
		if (mainNumpad != null) {
			mainNumpad.setDynamicProperty("targetId", "pinBox");
		}
	}

	@Listen("onClick = #pinBox; onFocus = #pinBox")
	public void onPinBoxActivate(Event event) {
		if (mainNumpad != null) {
			mainNumpad.setDynamicProperty("targetId", "pinBox");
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
		try {
			// Encrypt PIN
			String encryptedPin = pinEncryptionService.encryptPin(pin);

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

		} catch (AuthenticationException e) {
			AtmMessageBox.showError("Authentication failed: " + e.getMessage(), "Error");
		} catch (NetworkException e) {
			AtmMessageBox.showError("Network error: " + e.getMessage(), "Error");
		} catch (Exception e) {
			AtmMessageBox.showError("Error fetching balance: " + e.getMessage(), "Error");
			e.printStackTrace();
		}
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
