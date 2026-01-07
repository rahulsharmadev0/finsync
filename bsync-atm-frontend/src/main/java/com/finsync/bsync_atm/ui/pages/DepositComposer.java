package com.finsync.bsync_atm.ui.pages;

import java.util.UUID;

import org.zkoss.zk.ui.select.annotation.WireVariable;
import org.zkoss.zk.ui.Component;
import org.zkoss.zk.ui.Executions;
import org.zkoss.zk.ui.event.Event;
import org.zkoss.zk.ui.select.annotation.Listen;
import org.zkoss.zk.ui.select.annotation.Wire;
import org.zkoss.zul.Textbox;

import com.finsync.bsync_atm.logic.exception.AuthenticationException;
import com.finsync.bsync_atm.logic.exception.NetworkException;
import com.finsync.bsync_atm.logic.service.PinEncryptionService;
import com.finsync.bsync_atm.ui.util.AmountFormattingUtil;
import com.finsync.bsync_atm.ui.util.AtmMessageBox;
import com.finsync.bsync_atm.ui.util.NumpadControllerBase;
import com.finsync.bsync_atm.ui.util.PinValidationUtil;
import com.finsync.bankingsystem.gateway.grpc.atm.Amount;
import com.finsync.bankingsystem.gateway.grpc.atm.DepositRequest;
import com.finsync.bankingsystem.gateway.grpc.atm.DepositResponse;
import com.finsync.bankingsystem.gateway.grpc.atm.TransactionStatus;

/**
 * Deposit page composer - handles cash deposit operations.
 */
public class DepositComposer extends BaseComposer<Component> {
	private static final long serialVersionUID = 1L;

	@Wire
	private Textbox amountBox;

	@Wire
	private Textbox pinBox;

	@WireVariable
	private PinEncryptionService pinEncryptionService;

	@Wire
	private com.finsync.bsync_atm.ui.macros.Numpad mainNumpad;

	private NumpadControllerBase numpadController;

	@Override
	protected void doAfterComposeAuthenticated(Component comp) throws Exception {
		numpadController = new NumpadControllerBase(mainNumpad);
		numpadController.setTarget("amountBox");
	}

	@Listen("onClick = #amountBox; onFocus = #amountBox")
	public void onAmountBoxActivate(Event event) {
		numpadController.setTarget("amountBox");
	}

	@Listen("onClick = #pinBox; onFocus = #pinBox")
	public void onPinBoxActivate(Event event) {
		numpadController.setTarget("pinBox");
	}

	@Listen("onNumpadInput = #amountBox; onChange = #amountBox")
	public void onAmountInput(Event event) {
		amountBox.setValue(AmountFormattingUtil.normalizeAmountInput(amountBox.getValue()));
	}

	@Listen("onNumpadInput = #pinBox")
	public void onPinInput(Event event) {
		pinBox.setValue(PinValidationUtil.normalizePinInput(pinBox.getValue()));
	}

	@Listen("onClick = #depositBtn")
	public void onDeposit(Event event) {
		try {
			double amount = AmountFormattingUtil.parseAmountOrThrow(amountBox.getValue());
			PinValidationUtil.validatePinOrThrow(pinBox.getValue());

			AtmMessageBox.showConfirm(
					"Deposit ₹" + String.format("%.2f", amount) + "?",
					"Confirm Deposit",
					evt -> {
						if (AtmMessageBox.ON_YES.equals(evt.getName())) {
							processDeposit(amount, pinBox.getValue());
						}
					});

		} catch (IllegalArgumentException e) {
			AtmMessageBox.showError(e.getMessage(), "Invalid Input");
		}
	}

	private void processDeposit(double amount, String pin) {
		try {
			String encryptedPin = pinEncryptionService.encryptPin(pin);
			DepositRequest request = DepositRequest.newBuilder()
					.setSessionToken(atmSessionManager.getSessionToken())
					.setAmount(Amount.newBuilder()
							.setValue(amount)
							.setCurrency("INR")
							.build())
					.setEncryptedPin(encryptedPin)
					.setIdempotencyKey(UUID.randomUUID().toString())
					.build();

			DepositResponse response = gatewayGrpcClient.deposit(request);

			if (response.getStatus() == TransactionStatus.APPROVED) {
				atmSessionManager.setLastTransaction(response);
				if (response.hasBalance()) {
					atmSessionManager.setCachedBalance(response.getBalance().getValue());
				}
				pinBox.setValue("");
				amountBox.setValue("");
				Executions.sendRedirect("receipt.zul");
			} else {
				AtmMessageBox.showError("Deposit failed: " + response.getStatus().name(), "Transaction Failed");
			}

		} catch (AuthenticationException e) {
			AtmMessageBox.showError("Authentication failed: " + e.getMessage(), "Error");
		} catch (NetworkException e) {
			AtmMessageBox.showError("Network error: " + e.getMessage(), "Error");
		} catch (Exception e) {
			AtmMessageBox.showError("Error processing deposit: " + e.getMessage(), "Error");
		}
	}

	@Listen("onClick = #backBtn")
	public void onBack(Event event) {
		Executions.sendRedirect("main-menu.zul");
	}
}
