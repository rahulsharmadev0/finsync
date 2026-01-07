package com.finsync.bsync_atm.ui.pages;

import org.zkoss.zk.ui.Component;
import org.zkoss.zk.ui.Executions;
import org.zkoss.zk.ui.event.Event;
import org.zkoss.zk.ui.select.annotation.Listen;
import org.zkoss.zk.ui.select.annotation.Wire;
import org.zkoss.zul.Textbox;

import com.finsync.bsync_atm.logic.exception.AuthenticationException;
import com.finsync.bsync_atm.logic.exception.NetworkException;
import com.finsync.bsync_atm.logic.util.HashUtil;
import com.finsync.bsync_atm.ui.util.AtmMessageBox;
import com.finsync.bsync_atm.ui.util.FormatUtil;
import com.finsync.bsync_atm.ui.util.NumpadControllerBase;
import com.finsync.bankingsystem.gateway.grpc.atm.AuthInitRequest;
import com.finsync.bankingsystem.gateway.grpc.atm.AuthInitResponse;

/**
 * Virtual Card Login page — composer explicitly sets numpad's target via
 * setDynamicProperty.
 */
public class VirtualCardLoginComposer extends BaseComposer<Component> {

	private static final long serialVersionUID = 5615908697032033855L;

	@Wire
	private Textbox cardNumberBox;
	@Wire
	private Textbox expiryBox;
	@Wire
	private Textbox cvvBox;

	@Wire
	private com.finsync.bsync_atm.ui.macros.Numpad mainNumpad;

	@Wire
	private Component footerComp;

	private NumpadControllerBase numpadController;

	@Override
	protected boolean requiresAuthentication() {
		return false;
	}

	@Override
	protected void doAfterComposeAuthenticated(Component comp) throws Exception {
		numpadController = new NumpadControllerBase(mainNumpad);
		numpadController.setTarget("cardNumberBox");
	}

	@Listen("onClick = #cardNumberBox; onFocus = #cardNumberBox")
	public void onCardNumberBoxActivate(Event event) {
		numpadController.setTarget("cardNumberBox");
	}

	@Listen("onClick = #expiryBox; onFocus = #expiryBox")
	public void onExpiryBoxActivate(Event event) {
		numpadController.setTarget("expiryBox");
	}

	@Listen("onClick = #cvvBox; onFocus = #cvvBox")
	public void onCvvBoxActivate(Event event) {
		numpadController.setTarget("cvvBox");
	}

	@Listen("onNumpadInput = #cardNumberBox")
	public void onCardNumberInput(Event event) {
		cardNumberBox.setValue(FormatUtil.formatCardNumber(cardNumberBox.getValue()));
	}

	@Listen("onNumpadInput = #expiryBox")
	public void onExpiryInput(Event event) {
		expiryBox.setValue(FormatUtil.formatExpiry(expiryBox.getValue()));
	}

	@Listen("onNumpadInput = #cvvBox")
	public void onCvvInput(Event event) {
		String digitsOnly = FormatUtil.cleanDigits(cvvBox.getValue());
		if (digitsOnly.length() > 3) {
			digitsOnly = digitsOnly.substring(0, 3);
		}
		cvvBox.setValue(digitsOnly);
	}
	@Listen("onClick = #verifyBtn")
	public void onVerify(Event event) {
		String cardNum = cardNumberBox.getValue();
		String exp = expiryBox.getValue();
		String cvvVal = cvvBox.getValue();

		String cleanCardNumber = FormatUtil.cleanDigits(cardNum);
		String cleanCvv = FormatUtil.cleanDigits(cvvVal);
		String cleanExpiry = FormatUtil.cleanDigits(exp);
		String formattedExpiry = "";

		if (cleanExpiry.length() >= 6) {
			formattedExpiry = cleanExpiry.substring(0, 2) + "/" + cleanExpiry.substring(2, 6);
		}

		// Validate inputs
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

		AtmMessageBox.showInfo("Verifying card details...", "Please Wait");

		try {
			atmSessionManager.clearSession();
			String cvvHash = HashUtil.hashCvv(cleanCvv);

			AuthInitRequest authRequest = AuthInitRequest.newBuilder()
					.setAtmId(atmSessionManager.getBoundAtmId())
					.setCardNumber(cleanCardNumber)
					.setExpiry(formattedExpiry)
					.setCvvHash(cvvHash)
					.build();

			AuthInitResponse authResponse = gatewayGrpcClient.initAuth(authRequest);

			atmSessionManager.setAuthResponse(authResponse);
			atmSessionManager.setCardDetails(cleanCardNumber, formattedExpiry, cleanCvv);

			if (!authResponse.getSessionToken().isEmpty()) {
				AtmMessageBox.show(
						"Card verified successfully!\nCardholder: " + authResponse.getCardHolderName() +
								"\nAccount: " + authResponse.getAccountNumber(),
						"Success",
						AtmMessageBox.OK,
						AtmMessageBox.SUCCESS,
						evt -> Executions.sendRedirect("main-menu.zul"));
			} else {
				AtmMessageBox.showError("Card validation failed. Please check your card details.", "Validation Failed");
			}

		} catch (AuthenticationException e) {
			AtmMessageBox.showError("Invalid card details: " + e.getMessage(), "Authentication Failed");
		} catch (NetworkException e) {
			AtmMessageBox.showError("Network error: " + e.getMessage(), "Network Error");
		} catch (Exception e) {
			AtmMessageBox.showError("An unexpected error occurred: " + e.getMessage(), "Error");
		}
	}

	@Listen("onClick = #backBtn")
	public void onBack(Event event) {
		Executions.sendRedirect("select-language.zul");
	}

}
