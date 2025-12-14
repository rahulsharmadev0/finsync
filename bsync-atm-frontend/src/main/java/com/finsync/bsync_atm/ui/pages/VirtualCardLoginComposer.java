package com.finsync.bsync_atm.ui.pages;

import org.zkoss.zk.ui.Component;
import org.zkoss.zk.ui.Executions;
import org.zkoss.zk.ui.event.Event;
import org.zkoss.zk.ui.select.SelectorComposer;
import org.zkoss.zk.ui.select.annotation.Listen;
import org.zkoss.zk.ui.select.annotation.Wire;
import org.zkoss.zul.Textbox;

import com.finsync.bsync_atm.logic.config.AtmConfig;
import com.finsync.bsync_atm.logic.exception.AuthenticationException;
import com.finsync.bsync_atm.logic.exception.NetworkException;
import com.finsync.bsync_atm.logic.service.AtmSessionManager;
import com.finsync.bsync_atm.logic.service.GatewayGrpcClient;
import com.finsync.bsync_atm.logic.util.HashUtil;
import com.finsync.bsync_atm.ui.macros.Numpad;
import com.finsync.bsync_atm.ui.util.AtmMessageBox;
import com.finsync.bankingsystem.gateway.grpc.atm.AuthInitRequest;
import com.finsync.bankingsystem.gateway.grpc.atm.AuthInitResponse;

/**
 * Virtual Card Login page — composer explicitly sets numpad's target via
 * setDynamicProperty.
 */
public class VirtualCardLoginComposer extends SelectorComposer<Component> {

	private static final long serialVersionUID = 5615908697032033855L;

	@Wire
	private Textbox cardNumberBox;
	@Wire
	private Textbox expiryBox;
	@Wire
	private Textbox cvvBox;
	@Wire
	private Numpad mainNumpad;

	@Wire
	private Component footerComp;

	private void setNumpadTarget(String targetId) {
		mainNumpad.setDynamicProperty("targetId", targetId);
	}

	@Listen("onClick = #cardNumberBox; onFocus = #cardNumberBox")
	public void onCardNumberBoxActivate(Event event) {
		setNumpadTarget("cardNumberBox");
	}

	@Listen("onClick = #expiryBox; onFocus = #expiryBox")
	public void onExpiryBoxActivate(Event event) {
		setNumpadTarget("expiryBox");

	}

	@Listen("onClick = #cvvBox; onFocus = #cvvBox")
	public void onCvvBoxActivate(Event event) {
		setNumpadTarget("cvvBox");
	}

	// Numpad input handlers (as you already had)

	@Override
	public void doAfterCompose(Component comp) throws Exception {
		super.doAfterCompose(comp);

		// Hide exit button in footer (not needed for login screen)
		if (footerComp != null) {
			Component exitBtn = footerComp.getFellowIfAny("exitBtn");
			if (exitBtn != null) {
				exitBtn.setVisible(false);
			}
		}
	}

	// --------------------------------------------------------------------
	@Listen("onNumpadInput = #cardNumberBox")
	public void onCardNumberInput(Event event) {
		String value = cardNumberBox.getValue();
		String digitsOnly = value.replaceAll("[^0-9]", "");
		if (digitsOnly.length() > 16)
			digitsOnly = digitsOnly.substring(0, 16);
		StringBuilder formatted = new StringBuilder();
		for (int i = 0; i < digitsOnly.length(); i++) {
			if (i > 0 && i % 4 == 0)
				formatted.append(" - ");
			formatted.append(digitsOnly.charAt(i));
		}
		cardNumberBox.setValue(formatted.toString());
	}

	@Listen("onNumpadInput = #expiryBox")
	public void onExpiryInput(Event event) {
		String value = expiryBox.getValue();
		String digitsOnly = value.replaceAll("[^0-9]", "");
		if (digitsOnly.length() > 6)
			digitsOnly = digitsOnly.substring(0, 6);
		if (digitsOnly.length() >= 2) {
			String formatted = digitsOnly.substring(0, 2);
			if (digitsOnly.length() > 2)
				formatted += "/" + digitsOnly.substring(2);
			expiryBox.setValue(formatted);
		}
	}

	@Listen("onNumpadInput = #cvvBox")
	public void onCvvInput(Event event) {
		String value = cvvBox.getValue();
		String digitsOnly = value.replaceAll("[^0-9]", "");
		if (digitsOnly.length() > 3)
			digitsOnly = digitsOnly.substring(0, 3);
		cvvBox.setValue(digitsOnly);
	}

	// --------------------------------------------------------------------
	// Verify / nav handlers - with Gateway integration
	// --------------------------------------------------------------------
	@Listen("onClick = #verifyBtn")
	public void onVerify(Event event) {
		String cardNum = cardNumberBox.getValue();
		String exp = expiryBox.getValue();
		String cvvVal = cvvBox.getValue();

		// Clean input values
		String cleanCardNumber = cardNum.replaceAll("[^0-9]", "");
		String cleanCvv = cvvVal;

		// Format expiry to MM/yyyy format
		String cleanExpiry = exp.replaceAll("[^0-9]", "");
		String formattedExpiry = "";
		if (cleanExpiry.length() >= 6) {
			// Convert MMYYYY to MM/yyyy
			formattedExpiry = cleanExpiry.substring(0, 2) + "/" + cleanExpiry.substring(2, 6);
		}

		// Validate inputs locally first
		if (cleanCardNumber.isEmpty() || cleanCardNumber.length() != 16) {
			AtmMessageBox.showError("Please enter a valid 16-digit card number", "Invalid Input");
			return;
		}

		if (formattedExpiry.isEmpty() || !formattedExpiry.matches("\\d{2}/\\d{4}")) {
			AtmMessageBox.showError("Please enter a valid expiry date (MMYYYY)", "Invalid Input");
			return;
		}

		if (cleanCvv.isEmpty() || cleanCvv.length() != 3) {
			AtmMessageBox.showError("Please enter a valid 3-digit CVV", "Invalid Input");
			return;
		}

		// Show loading message
		AtmMessageBox.showInfo("Verifying card details...", "Please Wait");

		// Call Gateway API to verify card
		try {
			AtmConfig config = AtmConfig.getInstance();
			GatewayGrpcClient client = GatewayGrpcClient.getInstance();
			AtmSessionManager sessionManager = AtmSessionManager.getInstance();

			// Clear any previous session data to ensure a clean slate
			sessionManager.clearSession();

			// Hash the CVV using SHA-256
			String cvvHash = HashUtil.hashCvv(cleanCvv);

			// Create auth init request using proto builder
			AuthInitRequest authRequest = AuthInitRequest.newBuilder()
					.setAtmId(config.getAtmId())
					.setCardNumber(cleanCardNumber)
					.setExpiry(formattedExpiry)
					.setCvvHash(cvvHash)
					.build(); // Call Gateway gRPC API
			AuthInitResponse authResponse = client.initAuth(authRequest);

			// Store card info and auth response in session
			sessionManager.setAuthResponse(authResponse);
			sessionManager.setCardDetails(cleanCardNumber, formattedExpiry, cleanCvv);

			// Check if session token was provided (means card is valid)
			if (!authResponse.getSessionToken().isEmpty()) {
				// Card verified successfully - redirect to PIN entry
				AtmMessageBox.show(
						"Card verified successfully!\nCardholder: " + authResponse.getCardHolderName() +
								"\nAccount: " + authResponse.getAccountNumber(),
						"Success",
						AtmMessageBox.OK,
						AtmMessageBox.SUCCESS,
						evt -> {
							// Proceed to Main Menu
							Executions.sendRedirect("main-menu.zul");
						});
			} else {
				// Card validation failed
				AtmMessageBox.showError(
						"Card validation failed. Please check your card details.",
						"Validation Failed");
			}

		} catch (AuthenticationException e) {
			// Authentication failed - invalid card details
			AtmMessageBox.showError(
					"Invalid card details: " + e.getMessage(),
					"Authentication Failed");
		} catch (NetworkException e) {
			// Network error
			AtmMessageBox.showError(
					"Network error: " + e.getMessage() + "\nPlease check your connection and try again.",
					"Network Error");
		} catch (Exception e) {
			// Unexpected error
			AtmMessageBox.showError(
					"An unexpected error occurred: " + e.getMessage(),
					"Error");
			e.printStackTrace();
		}
	}

	@Listen("onClick = #backBtn")
	public void onBack(Event event) {
		Executions.sendRedirect("index.zul");
	}

	@Listen("onExit = #footerComp")
	public void onExit(Event event) {
		AtmMessageBox.showConfirm("Are you sure you want to exit?", "Confirm Exit", evt -> {
			if (AtmMessageBox.ON_YES.equals(evt.getName())) {
				// Clear session just in case
				AtmSessionManager.getInstance().clearSession();
				Executions.sendRedirect("select-language.zul");
			}
		});
	}
}
