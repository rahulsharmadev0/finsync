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
import com.finsync.bsync_atm.ui.util.NumpadControllerBase;
import com.finsync.bsync_atm.ui.util.PinValidationUtil;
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

	private NumpadControllerBase numpadController;

	@Override
	protected void doAfterComposeAuthenticated(Component comp) throws Exception {
		numpadController = new NumpadControllerBase(mainNumpad);
		numpadController.setTarget("oldPinBox");
	}

	@Listen("onClick = #oldPinBox; onFocus = #oldPinBox")
	public void onOldPinBoxActivate(Event event) {
		numpadController.setTarget("oldPinBox");
	}

	@Listen("onClick = #newPinBox; onFocus = #newPinBox")
	public void onNewPinBoxActivate(Event event) {
		numpadController.setTarget("newPinBox");
	}

	@Listen("onClick = #confirmPinBox; onFocus = #confirmPinBox")
	public void onConfirmPinBoxActivate(Event event) {
		numpadController.setTarget("confirmPinBox");
	}

	@Listen("onNumpadInput = #oldPinBox")
	public void onOldPinInput(Event event) {
		oldPinBox.setValue(PinValidationUtil.normalizePinInput(oldPinBox.getValue()));
	}

	@Listen("onNumpadInput = #newPinBox")
	public void onNewPinInput(Event event) {
		newPinBox.setValue(PinValidationUtil.normalizePinInput(newPinBox.getValue()));
	}

	@Listen("onNumpadInput = #confirmPinBox")
	public void onConfirmPinInput(Event event) {
		confirmPinBox.setValue(PinValidationUtil.normalizePinInput(confirmPinBox.getValue()));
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
		try {
			PinValidationUtil.validatePinOrThrow(oldPinBox.getValue());
			
			step1Layout.setVisible(false);
			step2Layout.setVisible(true);
			actionBtn.setLabel("Change Now");
			currentStep = 2;
			numpadController.setTarget("newPinBox");
			newPinBox.setFocus(true);
		} catch (IllegalArgumentException e) {
			AtmMessageBox.showError(e.getMessage(), "Invalid Input");
		}
	}

	private void processStep2() {
		try {
			String oldPin = oldPinBox.getValue();
			String newPin = newPinBox.getValue();
			String confirmPin = confirmPinBox.getValue();

			PinValidationUtil.validatePinOrThrow(oldPin);
			PinValidationUtil.validatePinOrThrow(newPin);
			PinValidationUtil.validatePinOrThrow(confirmPin);

			if (!newPin.equals(confirmPin)) {
				throw new IllegalArgumentException("New PIN and confirm PIN do not match");
			}

			if (oldPin.equals(newPin)) {
				throw new IllegalArgumentException("New PIN must be different from old PIN");
			}

			AtmMessageBox.showConfirm(
					"Are you sure you want to change your PIN?",
					"Confirm PIN Change",
					evt -> {
						if (AtmMessageBox.ON_YES.equals(evt.getName())) {
							processPinChange(oldPin, newPin);
						}
					});

		} catch (IllegalArgumentException e) {
			AtmMessageBox.showError(e.getMessage(), "Invalid Input");
		}
	}

	private void processPinChange(String oldPin, String newPin) {
		try {
			String encryptedOldPin = pinEncryptionService.encryptPin(oldPin);
			String encryptedNewPin = pinEncryptionService.encryptPin(newPin);

			PinChangeRequest request = PinChangeRequest.newBuilder()
					.setSessionToken(atmSessionManager.getSessionToken())
					.setEncryptedOldPin(encryptedOldPin)
					.setEncryptedNewPin(encryptedNewPin)
					.build();

			PinChangeResponse response = gatewayGrpcClient.changePin(request);

			if (response.getStatus() == TransactionStatus.APPROVED) {
				oldPinBox.setValue("");
				newPinBox.setValue("");
				confirmPinBox.setValue("");
				atmSessionManager.setEncryptedPin(encryptedNewPin);

				AtmMessageBox.show(
						"PIN changed successfully!",
						"Success",
						AtmMessageBox.OK,
						AtmMessageBox.SUCCESS,
						evt -> Executions.sendRedirect("main-menu.zul"));
			} else {
				AtmMessageBox.showError("PIN change failed: " + response.getMessage(), "Failed");
			}

		} catch (AuthenticationException e) {
			AtmMessageBox.showError("Authentication failed: " + e.getMessage(), "Error");
		} catch (NetworkException e) {
			AtmMessageBox.showError("Network error: " + e.getMessage(), "Error");
		} catch (Exception e) {
			AtmMessageBox.showError("Error changing PIN: " + e.getMessage(), "Error");
		}
	}

	@Listen("onClick = #backBtn")
	public void onBack(Event event) {
		Executions.sendRedirect("main-menu.zul");
	}
}
