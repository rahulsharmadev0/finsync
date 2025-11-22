package com.finsync.bsync_atm.ui.pages;

import org.zkoss.zk.ui.Component;
import org.zkoss.zk.ui.Executions;
import org.zkoss.zk.ui.event.Event;
import org.zkoss.zk.ui.select.SelectorComposer;
import org.zkoss.zk.ui.select.annotation.Listen;
import org.zkoss.zk.ui.select.annotation.Wire;
import org.zkoss.zul.Messagebox;
import org.zkoss.zul.Textbox;

import com.finsync.bsync_atm.logic.config.AtmConfig;
import com.finsync.bsync_atm.logic.exception.AuthenticationException;
import com.finsync.bsync_atm.logic.exception.NetworkException;
import com.finsync.bsync_atm.logic.service.AtmSessionManager;
import com.finsync.bsync_atm.logic.service.GatewayGrpcClient;
import com.finsync.bsync_atm.logic.util.HashUtil;
import com.finsync.bsync_atm.ui.macros.Numpad;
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

	// --------------------------------------------------------------------
	// Numpad input handlers (as you already had)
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
			Messagebox.show("Please enter a valid 16-digit card number", "Invalid Input", Messagebox.OK, Messagebox.ERROR);
			return;
		}
		
		if (formattedExpiry.isEmpty() || !formattedExpiry.matches("\\d{2}/\\d{4}")) {
			Messagebox.show("Please enter a valid expiry date (MMYYYY)", "Invalid Input", Messagebox.OK, Messagebox.ERROR);
			return;
		}
		
		if (cleanCvv.isEmpty() || cleanCvv.length() != 3) {
			Messagebox.show("Please enter a valid 3-digit CVV", "Invalid Input", Messagebox.OK, Messagebox.ERROR);
			return;
		}

		// Show loading message
		Messagebox.show("Verifying card details...", "Please Wait", Messagebox.OK, Messagebox.INFORMATION);

		// Call Gateway API to verify card
		try {
			AtmConfig config = AtmConfig.getInstance();
		GatewayGrpcClient client = GatewayGrpcClient.getInstance();
		AtmSessionManager sessionManager = AtmSessionManager.getInstance();

		// Hash the CVV using SHA-256
		String cvvHash = HashUtil.hashCvv(cleanCvv);

		// Create auth init request using proto builder
		AuthInitRequest authRequest = AuthInitRequest.newBuilder()
			.setAtmId(config.getAtmId())
			.setCardNumber(cleanCardNumber)
			.setExpiry(formattedExpiry)
			.setCvvHash(cvvHash)
			.build();			// Call Gateway gRPC API
			AuthInitResponse authResponse = client.initAuth(authRequest);

			// Store card info and auth response in session
			sessionManager.setAuthResponse(authResponse);
			sessionManager.setCardDetails(cleanCardNumber, formattedExpiry, cleanCvv);

			// Check if session token was provided (means card is valid)
			if (!authResponse.getSessionToken().isEmpty()) {
				// Card verified successfully - redirect to PIN entry
				Messagebox.show(
					"Card verified successfully!\nCardholder: " + authResponse.getCardHolderName() + 
					"\nAccount: " + authResponse.getAccountNumber(),
					"Success",
					Messagebox.OK,
					Messagebox.INFORMATION,
					evt -> {
						// Proceed to PIN verification page
						Executions.sendRedirect("virtual-card-login-otp.zul");
					}
				);
			} else {
				// Card validation failed
				Messagebox.show(
					"Card validation failed. Please check your card details.",
					"Validation Failed",
					Messagebox.OK,
					Messagebox.ERROR
				);
			}

		} catch (AuthenticationException e) {
			// Authentication failed - invalid card details
			Messagebox.show(
				"Invalid card details: " + e.getMessage(),
				"Authentication Failed",
				Messagebox.OK,
				Messagebox.ERROR
			);
		} catch (NetworkException e) {
			// Network error
			Messagebox.show(
				"Network error: " + e.getMessage() + "\nPlease check your connection and try again.",
				"Network Error",
				Messagebox.OK,
				Messagebox.ERROR
			);
		} catch (Exception e) {
			// Unexpected error
			Messagebox.show(
				"An unexpected error occurred: " + e.getMessage(),
				"Error",
				Messagebox.OK,
				Messagebox.ERROR
			);
			e.printStackTrace();
		}
	}

	@Listen("onClick = #backBtn")
	public void onBack(Event event) {
		Executions.sendRedirect("index.zul");
	}

	@Listen("onClick = #exitBtn")
	public void onExit(Event event) {
		Messagebox.show("Are you sure you want to exit?", "Confirm Exit", Messagebox.YES | Messagebox.NO,
				Messagebox.QUESTION, evt -> {
					if (Messagebox.ON_YES.equals(evt.getName()))
						Executions.sendRedirect("index.zul");
				});
	}
}
