package com.finsync.bsync_atm.ui.pages;

import org.zkoss.zk.ui.Component;
import org.zkoss.zk.ui.Executions;
import org.zkoss.zk.ui.event.Event;
import org.zkoss.zk.ui.select.SelectorComposer;
import org.zkoss.zk.ui.select.annotation.Listen;
import org.zkoss.zk.ui.select.annotation.Wire;
import org.zkoss.zul.Messagebox;
import org.zkoss.zul.Textbox;

import com.finsync.bsync_atm.logic.service.AtmSessionManager;
import com.finsync.bsync_atm.logic.service.PinEncryptionService;
import com.finsync.bsync_atm.ui.macros.Numpad;

/**
 * PIN verification page composer.
 * In the new proto design, InitAuth already returns a session token,
 * so this page simply captures and stores the PIN for future operations.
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
		if (sessionManager.getAuthResponse() == null || !sessionManager.isAuthenticated()) {
			// No auth response or session token, redirect back to card entry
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
		
		// In new proto design: session token is already available from InitAuth.
		// We just encrypt and store the PIN for use in subsequent operations.
		AtmSessionManager sessionManager = AtmSessionManager.getInstance();
		
		try {
			// Encrypt PIN for storage (will be used in all transaction requests)
			String encryptedPin = PinEncryptionService.encryptPin(pin);
			sessionManager.setEncryptedPin(encryptedPin);
			
			// Clear sensitive data from UI
			otpBox.setValue("");
			
			// PIN stored successfully - redirect to main menu
			String cardHolderName = sessionManager.getAuthResponse().getCardHolderName();
			Messagebox.show(
				"Welcome " + cardHolderName + "!",
				"Success",
				Messagebox.OK,
				Messagebox.INFORMATION,
				evt -> {
					// Navigate to main menu
					Executions.sendRedirect("main-menu.zul");
				}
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
		// Clear session and go back to card entry
		AtmSessionManager.getInstance().clearSession();
		Executions.sendRedirect("virtual-card-login.zul");
	}
}
