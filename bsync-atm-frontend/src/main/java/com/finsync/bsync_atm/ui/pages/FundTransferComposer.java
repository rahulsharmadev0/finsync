package com.finsync.bsync_atm.ui.pages;

import java.util.UUID;

import org.zkoss.zk.ui.select.annotation.WireVariable;
import org.zkoss.zk.ui.Component;
import org.zkoss.zk.ui.Executions;
import org.zkoss.zk.ui.event.Event;
import org.zkoss.zk.ui.select.annotation.Listen;
import org.zkoss.zk.ui.select.annotation.Wire;
import org.zkoss.zul.Button;
import org.zkoss.zul.Hbox;
import org.zkoss.zul.Label;
import org.zkoss.zul.Textbox;
import org.zkoss.zul.Vlayout;
import org.zkoss.zul.Window;

import com.finsync.bsync_atm.logic.exception.AuthenticationException;
import com.finsync.bsync_atm.logic.exception.NetworkException;
import com.finsync.bsync_atm.logic.service.PinEncryptionService;
import com.finsync.bsync_atm.ui.util.AmountFormattingUtil;
import com.finsync.bsync_atm.ui.util.AtmMessageBox;
import com.finsync.bsync_atm.ui.util.FormatUtil;
import com.finsync.bsync_atm.ui.util.NumpadControllerBase;
import com.finsync.bsync_atm.ui.util.PinValidationUtil;
import com.finsync.bankingsystem.gateway.grpc.atm.Amount;
import com.finsync.bankingsystem.gateway.grpc.atm.TransactionStatus;
import com.finsync.bankingsystem.gateway.grpc.atm.TransferRequest;
import com.finsync.bankingsystem.gateway.grpc.atm.TransferResponse;

public class FundTransferComposer extends BaseComposer<Component> {

	private static final long serialVersionUID = 1L;

	@WireVariable
	private PinEncryptionService pinEncryptionService;

	@Wire
	private com.finsync.bsync_atm.ui.macros.Numpad mainNumpad;

	@Wire
	private Window keyboardWin;

	// Layouts for steps
	@Wire
	private Vlayout step1Layout;
	@Wire
	private Vlayout step2Layout;
	@Wire
	private Vlayout step3Layout;

	// Inputs
	@Wire
	private Textbox accountNumberBox;
	@Wire
	private Textbox ifscCodeBox;
	@Wire
	private Textbox amountBox;
	@Wire
	private Textbox remarksBox;
	@Wire
	private Textbox pinBox;

	@Wire
	private Vlayout fundtransferContent;

	// Confirmation Labels
	@Wire
	private Label confirmAmountLabel;
	@Wire
	private Label confirmAccountLabel;

	@Wire
	private Button actionBtn;

	private int currentStep = 1;
	private NumpadControllerBase numpadController;

	@Override
	protected void doAfterComposeAuthenticated(Component comp) throws Exception {
		numpadController = new NumpadControllerBase(mainNumpad);
		initSteps();
	}

	private void initSteps() {
		currentStep = 1;
		step1Layout.setVisible(true);
		step2Layout.setVisible(false);
		step3Layout.setVisible(false);
		actionBtn.setLabel("Continue");
		showNumpad();
		accountNumberBox.setFocus(true);
		numpadController.setTarget("accountNumberBox");
	}

	// --- Step Logic ---

	@Listen("onClick = #actionBtn")
	public void onAction(Event event) {
		if (currentStep == 1) {
			validateAndProceedToStep2();
		} else if (currentStep == 2) {
			validateAndProceedToStep3();
		} else if (currentStep == 3) {
			processTransfer();
		}
	}

	private void validateAndProceedToStep2() {
		String accNum = accountNumberBox.getValue();
		String ifsc = ifscCodeBox.getValue();

		if (accNum.isEmpty() || ifsc.isEmpty()) {
			AtmMessageBox.showError("Please enter recipient account number and IFSC code", "Validation Error");
			return;
		}

		currentStep = 2;
		step1Layout.setVisible(false);
		step2Layout.setVisible(true);
		step3Layout.setVisible(false);
		actionBtn.setLabel("Proceed");

		showNumpad();
		amountBox.setFocus(true);
		numpadController.setTarget("amountBox");
	}

	private void validateAndProceedToStep3() {
		try {
			double amount = AmountFormattingUtil.parseAmountOrThrow(amountBox.getValue());

			confirmAmountLabel.setValue("Amount: ₹" + amountBox.getValue());
			confirmAccountLabel.setValue("To: " + accountNumberBox.getValue() + " (" + ifscCodeBox.getValue() + ")");

			currentStep = 3;
			step1Layout.setVisible(false);
			step2Layout.setVisible(false);
			step3Layout.setVisible(true);
			actionBtn.setLabel("Confirm & Transfer");

			showNumpad();
			pinBox.setFocus(true);
			numpadController.setTarget("pinBox");
		} catch (IllegalArgumentException e) {
			AtmMessageBox.showError(e.getMessage(), "Invalid Input");
		}
	}

	private void processTransfer() {
		try {
			PinValidationUtil.validatePinOrThrow(pinBox.getValue());

			String encryptedPin = pinEncryptionService.encryptPin(pinBox.getValue());
			double amount = AmountFormattingUtil.parseAmountOrThrow(amountBox.getValue());
			String recipientAccount = FormatUtil.cleanDigits(accountNumberBox.getValue());
			String recipientIfsc = ifscCodeBox.getValue();
			String remarks = remarksBox.getValue();

			TransferRequest request = TransferRequest.newBuilder()
					.setSessionToken(atmSessionManager.getSessionToken())
					.setEncryptedPin(encryptedPin)
					.setRecipientAccountNumber(recipientAccount)
					.setRecipientIfsc(recipientIfsc)
					.setRemarks(remarks)
					.setAmount(Amount.newBuilder().setValue(amount).setCurrency("INR").build())
					.setIdempotencyKey(UUID.randomUUID().toString())
					.build();

			TransferResponse response = gatewayGrpcClient.transfer(request);

			if (response.getStatus() == TransactionStatus.APPROVED) {
				atmSessionManager.setLastTransaction(response);
				if (response.hasBalance()) {
					atmSessionManager.setCachedBalance(response.getBalance().getValue());
				}
				Executions.sendRedirect("receipt.zul");
			} else {
				AtmMessageBox.showError("Transfer Failed: " + response.getStatus().name(), "Transaction Failed");
			}

		} catch (IllegalArgumentException e) {
			AtmMessageBox.showError(e.getMessage(), "Invalid Input");
		} catch (AuthenticationException e) {
			AtmMessageBox.showError("Authentication failed: " + e.getMessage(), "Error");
		} catch (NetworkException e) {
			AtmMessageBox.showError("Network error: " + e.getMessage(), "Error");
		} catch (Exception e) {
			AtmMessageBox.showError("Error processing transfer: " + e.getMessage(), "Error");
		}
	}

	// --- Input Targeting Logic ---

	/* Account Number -> Numpad */
	@Listen("onClick = #accountNumberBox; onFocus = #accountNumberBox")
	public void onAccountFocus(Event event) {
		showNumpad();
		numpadController.setTarget("accountNumberBox");
	}

	/* IFSC -> Keyboard */
	@Listen("onClick = #ifscCodeBox; onFocus = #ifscCodeBox")
	public void onIfscFocus(Event event) {
		showKeyboard();
		setKeyboardTarget("ifscCodeBox");
	}

	/* Amount -> Numpad */
	@Listen("onClick = #amountBox; onFocus = #amountBox")
	public void onAmountFocus(Event event) {
		showNumpad();
		numpadController.setTarget("amountBox");
	}

	/* Remarks -> Keyboard */
	@Listen("onClick = #remarksBox; onFocus = #remarksBox")
	public void onRemarksFocus(Event event) {
		showKeyboard();
		setKeyboardTarget("remarksBox");
	}

	/* PIN -> Numpad */
	@Listen("onClick = #pinBox; onFocus = #pinBox")
	public void onPinFocus(Event event) {
		showNumpad();
		numpadController.setTarget("pinBox");
	}

	// --- Helper Methods ---

	private void setKeyboardTarget(String targetId) {
		Component keyboard = keyboardWin.getFellowIfAny("mainKeyboard");
		if (keyboard instanceof org.zkoss.zk.ui.HtmlMacroComponent) {
			((org.zkoss.zk.ui.HtmlMacroComponent) keyboard).setDynamicProperty("targetId", targetId);
		}
	}

	private void showNumpad() {
		if (mainNumpad != null)
			mainNumpad.setVisible(true);
		fundtransferContent.setStyle("width:800px;");
		Component parent = step1Layout.getParent(); // mid-content
		Component hbox = parent != null ? parent.getParent() : null;

		if (hbox instanceof org.zkoss.zul.Hbox) {
			Hbox contentHBox = (Hbox) hbox;
			// use contentHBox safely
			contentHBox.setSpacing("20px");
		}
		if (keyboardWin != null)
			keyboardWin.setVisible(false);
	}

	private void showKeyboard() {
		if (mainNumpad != null)
			mainNumpad.setVisible(false);
		fundtransferContent.setStyle("width:1040px;");
		Component parent = step1Layout.getParent(); // mid-content
		Component hbox = parent != null ? parent.getParent() : null;

		if (hbox instanceof org.zkoss.zul.Hbox) {
			Hbox contentHBox = (Hbox) hbox;
			// use contentHBox safely
			contentHBox.setSpacing("0px");
		}

		if (keyboardWin != null) {
			keyboardWin.setVisible(true);
			try {
				keyboardWin.doOverlapped(); // Ensure it floats if needed/designed
			} catch (Exception e) {
			}
		}
	}

	@Listen("onNumpadInput = #amountBox; onChange = #amountBox")
	public void onAmountInput(Event event) {
		amountBox.setValue(AmountFormattingUtil.normalizeAmountInput(amountBox.getValue()));
	}

	@Listen("onNumpadInput = #accountNumberBox; onChange = #accountNumberBox")
	public void onAccountInput(Event event) {
		accountNumberBox.setValue(FormatUtil.formatAccountNumber(accountNumberBox.getValue()));
	}

	@Listen("onChange = #ifscCodeBox; onChanging = #ifscCodeBox")
	public void onIfscInput(Event event) {
		String value;
		if (event instanceof org.zkoss.zk.ui.event.InputEvent) {
			value = ((org.zkoss.zk.ui.event.InputEvent) event).getValue();
		} else {
			value = ifscCodeBox.getValue();
		}

		if (value != null) {
			String formatted = FormatUtil.formatIfsc(value);
			if (!value.equals(formatted)) {
				ifscCodeBox.setValue(formatted);
			}
		}
	}

	@Listen("onNumpadInput = #pinBox")
	public void onPinInput(Event event) {
		pinBox.setValue(PinValidationUtil.normalizePinInput(pinBox.getValue()));
	}

	@Listen("onClick = #backBtn")
	public void onBack(Event event) {
		if (currentStep > 1) {
			if (currentStep == 2) {
				initSteps();
			} else if (currentStep == 3) {
				currentStep = 2;
				step1Layout.setVisible(false);
				step2Layout.setVisible(true);
				step3Layout.setVisible(false);
				actionBtn.setLabel("Proceed");
				showNumpad();
				amountBox.setFocus(true);
				numpadController.setTarget("amountBox");
			}
		} else {
			Executions.sendRedirect("main-menu.zul");
		}
	}

}
