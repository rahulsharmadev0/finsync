package com.finsync.bsync_atm.ui.pages;

import org.zkoss.zk.ui.select.annotation.WireVariable;
import org.zkoss.zk.ui.Component;
import org.zkoss.zk.ui.Executions;
import org.zkoss.zk.ui.event.Event;
import org.zkoss.zk.ui.select.annotation.Listen;
import org.zkoss.zk.ui.select.annotation.Wire;
import org.zkoss.zul.Textbox;
import org.zkoss.zul.Vlayout;
import org.zkoss.zul.Button;

import com.finsync.bsync_atm.ui.util.AtmMessageBox;

import com.finsync.bsync_atm.logic.exception.AuthenticationException;
import com.finsync.bsync_atm.logic.exception.NetworkException;
import com.finsync.bsync_atm.logic.service.PinEncryptionService;
import com.finsync.bsync_atm.ui.util.FormatUtil;
import com.finsync.bankingsystem.gateway.grpc.atm.PinChangeRequest;
import com.finsync.bankingsystem.gateway.grpc.atm.PinChangeResponse;
import com.finsync.bankingsystem.gateway.grpc.atm.TransactionStatus;

/**
 * PIN Change page composer - handles ATM PIN change operations.
 */
public class PinChangeComposer extends BaseComposer<Component> {
	private static final long serialVersionUID = 1L;

	@Wire
	private Textbox oldPinBox;

	@Wire
	private Textbox newPinBox;

	@Wire
	private Textbox confirmPinBox;

	@Wire
	private Vlayout step1Layout;
	@Wire
	private Vlayout step2Layout;
	@Wire
	private Button actionBtn;

	private int currentStep = 1;

	@WireVariable
	private PinEncryptionService pinEncryptionService;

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
		setNumpadTarget("oldPinBox");
	}

	@Listen("onClick = #oldPinBox; onFocus = #oldPinBox")
	public void onOldPinBoxActivate(Event event) {
		setNumpadTarget("oldPinBox");
	}

	@Listen("onClick = #newPinBox; onFocus = #newPinBox")
	public void onNewPinBoxActivate(Event event) {
		setNumpadTarget("newPinBox");
	}

	@Listen("onClick = #confirmPinBox; onFocus = #confirmPinBox")
	public void onConfirmPinBoxActivate(Event event) {
		setNumpadTarget("confirmPinBox");
	}

	@Listen("onNumpadInput = #oldPinBox")
	public void onOldPinInput(Event event) {
		String value = oldPinBox.getValue();
		String digitsOnly = FormatUtil.cleanDigits(value);
		if (digitsOnly.length() > 4) {
			digitsOnly = digitsOnly.substring(0, 4);
		}
		oldPinBox.setValue(digitsOnly);
	}

	@Listen("onNumpadInput = #newPinBox")
	public void onNewPinInput(Event event) {
		String value = newPinBox.getValue();
		String digitsOnly = FormatUtil.cleanDigits(value);
		if (digitsOnly.length() > 4) {
			digitsOnly = digitsOnly.substring(0, 4);
		}
		newPinBox.setValue(digitsOnly);
	}

	@Listen("onNumpadInput = #confirmPinBox")
	public void onConfirmPinInput(Event event) {
		String value = confirmPinBox.getValue();
		String digitsOnly = FormatUtil.cleanDigits(value);
		if (digitsOnly.length() > 4) {
			digitsOnly = digitsOnly.substring(0, 4);
		}
		confirmPinBox.setValue(digitsOnly);
	}

	@Listen("onClick = #actionBtn")
	public void onAction(Event event) {
		if (currentStep == 1) {
			processStep1();
		} else {
			processStep2();
		}
	}

	private void processStep1() {
		String oldPin = oldPinBox.getValue();
		if (oldPin.isEmpty() || oldPin.length() != 4) {
			AtmMessageBox.showError("Please enter valid old PIN (4 digits)", "Invalid Input");
			return;
		}

		// Proceed to step 2
		step1Layout.setVisible(false);
		step2Layout.setVisible(true);
		actionBtn.setLabel("Change Now");

		// Set focus to new pin box
		currentStep = 2;
		setNumpadTarget("newPinBox");
		newPinBox.setFocus(true);
	}

	private void processStep2() {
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
				});
	}

	private void processPinChange(String oldPin, String newPin) {
		try {
			// Encrypt PINs
			String encryptedOldPin = pinEncryptionService.encryptPin(oldPin);
			String encryptedNewPin = pinEncryptionService.encryptPin(newPin);

			// Create PIN change request
			PinChangeRequest request = PinChangeRequest.newBuilder()
					.setSessionToken(atmSessionManager.getSessionToken())
					.setEncryptedOldPin(encryptedOldPin)
					.setEncryptedNewPin(encryptedNewPin)
					.build();

			// Call Gateway API
			PinChangeResponse response = gatewayGrpcClient.changePin(request);

			// Check status
			if (response.getStatus() == TransactionStatus.APPROVED) {
				// Clear all PIN fields
				oldPinBox.setValue("");
				newPinBox.setValue("");
				confirmPinBox.setValue("");

				// Update stored encrypted PIN with new one
				atmSessionManager.setEncryptedPin(encryptedNewPin);

				AtmMessageBox.show(
						"PIN changed successfully!",
						"Success",
						AtmMessageBox.OK,
						AtmMessageBox.SUCCESS,
						evt -> {
							// Redirect to main menu
							Executions.sendRedirect("main-menu.zul");
						});
			} else {
				AtmMessageBox.showError(
						"PIN change failed: " + response.getMessage(),
						"Failed");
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
