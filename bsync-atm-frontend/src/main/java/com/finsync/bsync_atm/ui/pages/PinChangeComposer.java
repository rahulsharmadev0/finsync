package com.finsync.bsync_atm.ui.pages;

import org.zkoss.zk.ui.Component;
import org.zkoss.zk.ui.Executions;
import org.zkoss.zk.ui.event.Event;
import org.zkoss.zk.ui.select.SelectorComposer;
import org.zkoss.zk.ui.select.annotation.Listen;
import org.zkoss.zk.ui.select.annotation.Wire;
import org.zkoss.zul.Textbox;

import com.finsync.bsync_atm.ui.util.AtmMessageBox;

import com.finsync.bsync_atm.logic.exception.AuthenticationException;
import com.finsync.bsync_atm.logic.exception.NetworkException;
import com.finsync.bsync_atm.logic.service.AtmSessionManager;
import com.finsync.bsync_atm.logic.service.GatewayGrpcClient;
import com.finsync.bsync_atm.logic.service.PinEncryptionService;
import com.finsync.bsync_atm.ui.macros.Numpad;
import com.finsync.bankingsystem.gateway.grpc.atm.PinChangeRequest;
import com.finsync.bankingsystem.gateway.grpc.atm.PinChangeResponse;
import com.finsync.bankingsystem.gateway.grpc.atm.TransactionStatus;

/**
 * PIN Change page composer - handles ATM PIN change operations.
 */
public class PinChangeComposer extends SelectorComposer<Component> {
	private static final long serialVersionUID = 1L;

	@Wire
	private Textbox oldPinBox;
	
	@Wire
	private Textbox newPinBox;
	
	@Wire
	private Textbox confirmPinBox;
	
	@Wire
	private Numpad mainNumpad;
	
	@Override
	public void doAfterCompose(Component comp) throws Exception {
		super.doAfterCompose(comp);
		
		// Check authentication
		AtmSessionManager sessionManager = AtmSessionManager.getInstance();
		if (!sessionManager.isAuthenticated()) {
			Executions.sendRedirect("virtual-card-login.zul");
			return;
		}
		
		// Set initial numpad target
		if (mainNumpad != null) {
			mainNumpad.setDynamicProperty("targetId", "oldPinBox");
		}
	}
	
	@Listen("onClick = #oldPinBox; onFocus = #oldPinBox")
	public void onOldPinBoxActivate(Event event) {
		if (mainNumpad != null) {
			mainNumpad.setDynamicProperty("targetId", "oldPinBox");
		}
	}
	
	@Listen("onClick = #newPinBox; onFocus = #newPinBox")
	public void onNewPinBoxActivate(Event event) {
		if (mainNumpad != null) {
			mainNumpad.setDynamicProperty("targetId", "newPinBox");
		}
	}
	
	@Listen("onClick = #confirmPinBox; onFocus = #confirmPinBox")
	public void onConfirmPinBoxActivate(Event event) {
		if (mainNumpad != null) {
			mainNumpad.setDynamicProperty("targetId", "confirmPinBox");
		}
	}
	
	@Listen("onNumpadInput = #oldPinBox")
	public void onOldPinInput(Event event) {
		String value = oldPinBox.getValue();
		String digitsOnly = value.replaceAll("[^0-9]", "");
		if (digitsOnly.length() > 4) {
			digitsOnly = digitsOnly.substring(0, 4);
		}
		oldPinBox.setValue(digitsOnly);
	}
	
	@Listen("onNumpadInput = #newPinBox")
	public void onNewPinInput(Event event) {
		String value = newPinBox.getValue();
		String digitsOnly = value.replaceAll("[^0-9]", "");
		if (digitsOnly.length() > 4) {
			digitsOnly = digitsOnly.substring(0, 4);
		}
		newPinBox.setValue(digitsOnly);
	}
	
	@Listen("onNumpadInput = #confirmPinBox")
	public void onConfirmPinInput(Event event) {
		String value = confirmPinBox.getValue();
		String digitsOnly = value.replaceAll("[^0-9]", "");
		if (digitsOnly.length() > 4) {
			digitsOnly = digitsOnly.substring(0, 4);
		}
		confirmPinBox.setValue(digitsOnly);
	}
	
	@Listen("onClick = #changePinBtn")
	public void onChangePin(Event event) {
		String oldPin = oldPinBox.getValue();
		String newPin = newPinBox.getValue();
		String confirmPin = confirmPinBox.getValue();
		
		// Validate inputs
		if (oldPin.isEmpty() || oldPin.length() != 4) {
			AtmMessageBox.showError("Please enter valid old PIN (4 digits)", "Invalid Input");
			return;
		}
		
		if (newPin.isEmpty() || newPin.length() != 4) {
			AtmMessageBox.showError("Please enter valid new PIN (4 digits)", "Invalid Input");
			return;
		}
		
		if (confirmPin.isEmpty() || confirmPin.length() != 4) {
			AtmMessageBox.showError("Please confirm new PIN (4 digits)", "Invalid Input");
			return;
		}
		
		// Check if new PIN and confirm PIN match
		if (!newPin.equals(confirmPin)) {
			AtmMessageBox.showError("New PIN and confirm PIN do not match", "PIN Mismatch");
			return;
		}
		
		// Check if new PIN is same as old PIN
		if (oldPin.equals(newPin)) {
			AtmMessageBox.showError("New PIN must be different from old PIN", "Invalid PIN");
			return;
		}
		
		// Confirm PIN change
		AtmMessageBox.showConfirm(
			"Are you sure you want to change your PIN?",
			"Confirm PIN Change",
			evt -> {
				if (AtmMessageBox.ON_YES.equals(evt.getName())) {
					processPinChange(oldPin, newPin);
				}
			}
		);
	}
	
	private void processPinChange(String oldPin, String newPin) {
		AtmSessionManager sessionManager = AtmSessionManager.getInstance();
		
		try {
			GatewayGrpcClient client = GatewayGrpcClient.getInstance();
			
			// Encrypt PINs
			String encryptedOldPin = PinEncryptionService.encryptPin(oldPin);
			String encryptedNewPin = PinEncryptionService.encryptPin(newPin);
			
			// Create PIN change request
			PinChangeRequest request = PinChangeRequest.newBuilder()
				.setSessionToken(sessionManager.getSessionToken())
				.setEncryptedOldPin(encryptedOldPin)
				.setEncryptedNewPin(encryptedNewPin)
				.build();
			
			// Call Gateway API
			PinChangeResponse response = client.changePin(request);
			
			// Check status
			if (response.getStatus() == TransactionStatus.APPROVED) {
				// Clear all PIN fields
				oldPinBox.setValue("");
				newPinBox.setValue("");
				confirmPinBox.setValue("");
				
				// Update stored encrypted PIN with new one
				sessionManager.setEncryptedPin(encryptedNewPin);
				
				AtmMessageBox.show(
					"PIN changed successfully!",
					"Success",
					AtmMessageBox.OK,
					AtmMessageBox.SUCCESS,
					evt -> {
						// Redirect to main menu
						Executions.sendRedirect("main-menu.zul");
					}
				);
			} else {
				AtmMessageBox.showError(
					"PIN change failed: " + response.getMessage(),
					"Failed"
				);
			}
			
		} catch (AuthenticationException e) {
			AtmMessageBox.showError("Authentication failed: " + e.getMessage(), "Error");
		} catch (NetworkException e) {
			AtmMessageBox.showError("Network error: " + e.getMessage(), "Error");
		} catch (Exception e) {
			AtmMessageBox.showError("Error changing PIN: " + e.getMessage(), "Error");
			e.printStackTrace();
		}
	}
	
	@Listen("onClick = #backBtn")
	public void onBack(Event event) {
		Executions.sendRedirect("main-menu.zul");
	}
}
