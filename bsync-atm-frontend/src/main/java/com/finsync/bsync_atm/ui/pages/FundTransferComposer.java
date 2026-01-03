package com.finsync.bsync_atm.ui.pages;

import java.util.UUID;

import org.springframework.beans.factory.annotation.Autowired;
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
import com.finsync.bsync_atm.logic.service.AtmSessionManager;
import com.finsync.bsync_atm.logic.service.GatewayGrpcClient;
import com.finsync.bsync_atm.logic.service.PinEncryptionService;
import com.finsync.bsync_atm.ui.util.AtmMessageBox;
import com.finsync.bankingsystem.gateway.grpc.atm.Amount;
import com.finsync.bankingsystem.gateway.grpc.atm.TransactionStatus;
import com.finsync.bankingsystem.gateway.grpc.atm.TransferRequest;
import com.finsync.bankingsystem.gateway.grpc.atm.TransferResponse;
import com.finsync.bsync_atm.ui.util.FormatUtil;

public class FundTransferComposer extends BaseComposer<Component> {

	private static final long serialVersionUID = 1L;

	@Autowired
	private AtmSessionManager atmSessionManager;

	@Autowired
	private GatewayGrpcClient gatewayGrpcClient;

	@Autowired
	private PinEncryptionService pinEncryptionService;

	// mainNumpad is in BaseComposer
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

	@Override
	protected void doAfterComposeAuthenticated(Component comp) throws Exception {
		// Authentication handled by BaseComposer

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
		setNumpadTarget("accountNumberBox");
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

		if (accNum.isEmpty()) {
			AtmMessageBox.showError("Please enter recipient account number", "Validation Error");
			return;
		}
		if (ifsc.isEmpty()) {
			AtmMessageBox.showError("Please enter IFSC code", "Validation Error");
			return;
		}

		// Proceed to Step 2
		currentStep = 2;
		step1Layout.setVisible(false);
		step2Layout.setVisible(true);
		step3Layout.setVisible(false);

		actionBtn.setLabel("Proceed");

		showNumpad();
		amountBox.setFocus(true);
		setNumpadTarget("amountBox");
	}

	private void validateAndProceedToStep3() {
		String amountStr = amountBox.getValue();

		if (amountStr.isEmpty()) {
			AtmMessageBox.showError("Please enter amount", "Validation Error");
			return;
		}

		// Use parseAmount for validation
		double amount = FormatUtil.parseAmount(amountStr);
		if (amount <= 0) {
			AtmMessageBox.showError("Amount must be greater than zero", "Invalid Amount");
			return;
		}

		// Update Confirmation Details
		confirmAmountLabel.setValue("Amount: ₹" + amountStr);
		confirmAccountLabel.setValue("To: " + accountNumberBox.getValue() + " (" + ifscCodeBox.getValue() + ")");

		// Proceed to Step 3
		currentStep = 3;
		step1Layout.setVisible(false);
		step2Layout.setVisible(false);
		step3Layout.setVisible(true);

		actionBtn.setLabel("Confirm & Transfer");

		showNumpad();
		pinBox.setFocus(true);
		setNumpadTarget("pinBox");
	}

	private void processTransfer() {
		String pin = pinBox.getValue();
		if (pin.isEmpty() || pin.length() != 4) {
			AtmMessageBox.showError("Please enter a valid 4-digit PIN", "Invalid PIN");
			return;
		}

		try {
			// Encrypt PIN
			String encryptedPin = pinEncryptionService.encryptPin(pin);

			// Use FormatUtil for cleaning amount
			double amount = FormatUtil.parseAmount(amountBox.getValue());
			String recipientAccount = accountNumberBox.getValue();
			String recipientIfsc = ifscCodeBox.getValue();
			String remarks = remarksBox.getValue(); // Optional - verify where to put remarks if Proto allows

			// Build Request
			// Assuming TransferRequest has these fields based on standard proto patterns
			// Check if setRecipientIfscCode or setRecipientIfsc exists. Using
			// setRecipientIfscCode as safer bet.
			// Or check with what AtmGrpcServiceImpl expects.
			// If errors update later.
			TransferRequest request = TransferRequest.newBuilder()
					.setSessionToken(atmSessionManager.getSessionToken())
					.setEncryptedPin(encryptedPin)
					.setRecipientAccountNumber(recipientAccount)
					.setRecipientIfsc(recipientIfsc) // Corrected from setRecipientIfscCode
					.setAmount(Amount.newBuilder().setValue(amount).setCurrency("INR").build())
					.setIdempotencyKey(UUID.randomUUID().toString())
					.build();

			// Call API
			TransferResponse response = gatewayGrpcClient.transfer(request);

			if (response.getStatus() == TransactionStatus.APPROVED) {
				atmSessionManager.setLastTransaction(response);
				if (response.hasBalance()) {
					atmSessionManager.setCachedBalance(response.getBalance().getValue());
				}

				// Redirect to Receipt
				Executions.sendRedirect("receipt.zul");
			} else {
				AtmMessageBox.showError(
						"Transfer Failed: " + response.getStatus().name() + " - " + response.getMessage(),
						"Transaction Failed");
			}

		} catch (AuthenticationException e) {
			AtmMessageBox.showError("Authentication failed: " + e.getMessage(), "Error");
		} catch (NetworkException e) {
			AtmMessageBox.showError("Network error: " + e.getMessage(), "Error");
		} catch (Exception e) {
			AtmMessageBox.showError("Error processing transfer: " + e.getMessage(), "Error");
			e.printStackTrace();
		}
	}

	// --- Input Targeting Logic ---

	/* Account Number -> Numpad */
	@Listen("onClick = #accountNumberBox; onFocus = #accountNumberBox")
	public void onAccountFocus(Event event) {
		showNumpad();
		setNumpadTarget("accountNumberBox");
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
		setNumpadTarget("amountBox");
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
		setNumpadTarget("pinBox");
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
		    Component parent = step1Layout.getParent();        // mid-content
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
			Component parent = step1Layout.getParent();        // mid-content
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
		String value = amountBox.getValue();
		// Remove existing commas and non-digits
		String digitsOnly = value.replaceAll("[^0-9]", "");

		if (digitsOnly.isEmpty()) {
			amountBox.setValue("");
			return;
		}

		try {
			// Parse as long to handle large amounts implies integers for ATM
			long amount = Long.parseLong(digitsOnly);
			amountBox.setValue(FormatUtil.formatAmount(amount));
		} catch (NumberFormatException e) {
			// Fallback
			amountBox.setValue(digitsOnly);
		}
	}

	@Listen("onNumpadInput = #accountNumberBox; onChange = #accountNumberBox")
	public void onAccountInput(Event event) {
		String value = accountNumberBox.getValue();
		// Use FormatUtil
		String digitsOnly = FormatUtil.cleanDigits(value);
		// Max length check
		if (digitsOnly.length() > 20) {
			digitsOnly = digitsOnly.substring(0, 20);
		}
		accountNumberBox.setValue(digitsOnly);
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
		String value = pinBox.getValue();
		String digitsOnly = value.replaceAll("[^0-9]", "");
		if (digitsOnly.length() > 4) {
			digitsOnly = digitsOnly.substring(0, 4);
		}
		pinBox.setValue(digitsOnly);
	}

	@Listen("onClick = #backBtn")
	public void onBack(Event event) {
		if (currentStep > 1) {
			// Go back one step
			if (currentStep == 2) {
				initSteps(); // Go to step 1
			} else if (currentStep == 3) {
				// Go to step 2
				currentStep = 2;
				step1Layout.setVisible(false);
				step2Layout.setVisible(true);
				step3Layout.setVisible(false);
				actionBtn.setLabel("Proceed");
				showNumpad();
				amountBox.setFocus(true);
				setNumpadTarget("amountBox");
			}
		} else {
			Executions.sendRedirect("main-menu.zul");
		}
	}

	

}
