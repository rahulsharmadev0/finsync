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
import com.finsync.bsync_atm.logic.service.GatewayGrpcClient.PinVerificationRequestDTO;
import com.finsync.bsync_atm.logic.service.GatewayGrpcClient.PinVerificationResponseDTO;
import com.finsync.bsync_atm.ui.macros.Numpad;

/**
 * PIN/OTP verification page composer - handles PIN verification with gateway
 */
public class VirtualCardLoginOtpComposer extends SelectorComposer<Component> {

	private static final long serialVersionUID = 1L;

	@Wire
	private Textbox otpBox;
	
	@Wire
	private Numpad mainNumpad;
	
	@Override
	public void doAfterCompose(Component comp) throws Exception {
		super.doAfterCompose(comp);
		
		// Check if card verification was completed
		AtmSessionManager sessionManager = AtmSessionManager.getInstance();
		if (sessionManager.getGrpcCardInfo() == null) {
			// No card info, redirect back to card entry
			Messagebox.show("Please verify your card first", "Error", Messagebox.OK, Messagebox.ERROR,
				evt -> Executions.sendRedirect("virtual-card-login.zul"));
		}
		
		// Set numpad target to PIN box
		if (mainNumpad != null) {
			mainNumpad.setDynamicProperty("targetId", "otpBox");
		}
	}
	
	@Listen("onClick = #otpBox; onFocus = #otpBox")
	public void onOtpBoxActivate(Event event) {
		if (mainNumpad != null) {
			mainNumpad.setDynamicProperty("targetId", "otpBox");
		}
	}
	
	@Listen("onNumpadInput = #otpBox")
	public void onPinInput(Event event) {
		String value = otpBox.getValue();
		String digitsOnly = value.replaceAll("[^0-9]", "");
		if (digitsOnly.length() > 4) {
			digitsOnly = digitsOnly.substring(0, 4);
		}
		otpBox.setValue(digitsOnly);
	}
	
	@Listen("onClick = #verifyBtn")
	public void onVerifyPin(Event event) {
		String pin = otpBox.getValue();
		
		// Validate PIN locally
		if (pin.isEmpty() || pin.length() != 4) {
			Messagebox.show("Please enter a valid 4-digit PIN", "Invalid PIN", Messagebox.OK, Messagebox.ERROR);
			return;
		}
		
		// Show loading message
		Messagebox.show("Verifying PIN...", "Please Wait", Messagebox.OK, Messagebox.INFORMATION);
		
		// Get stored card details
		AtmSessionManager sessionManager = AtmSessionManager.getInstance();
		String cardNumber = sessionManager.getCardNumber();
		String expiry = sessionManager.getCardExpiry();
		
		try {
			AtmConfig config = AtmConfig.getInstance();
			GatewayGrpcClient client = GatewayGrpcClient.getInstance();
			
			// Create PIN verification request
			PinVerificationRequestDTO pinRequest = new PinVerificationRequestDTO(
				config.getAtmId(),
				cardNumber,
				pin, // encrypted PIN
				expiry
			);
			
			// Call Gateway gRPC API to verify PIN
			PinVerificationResponseDTO pinResponse = client.verifyPin(pinRequest);
			
			// Store session token
			sessionManager.setSessionToken(pinResponse.sessionToken());
			
			// PIN verified successfully - redirect to welcome page
			Messagebox.show(
				"PIN verified successfully!\nWelcome " + pinResponse.cardHolderName(),
				"Success",
				Messagebox.OK,
				Messagebox.INFORMATION,
				evt -> {
					// Clear sensitive data
					otpBox.setValue("");
					// Navigate to welcome page
					Executions.sendRedirect("welcome.zul");
				}
			);
			
		} catch (AuthenticationException e) {
			// Authentication failed - invalid PIN
			Messagebox.show(
				"Invalid PIN: " + e.getMessage(),
				"Authentication Failed",
				Messagebox.OK,
				Messagebox.ERROR
			);
			// Clear PIN field for retry
			otpBox.setValue("");
		} catch (NetworkException e) {
			// Network error
			Messagebox.show(
				"Network error: " + e.getMessage() + "\nPlease try again.",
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
}

