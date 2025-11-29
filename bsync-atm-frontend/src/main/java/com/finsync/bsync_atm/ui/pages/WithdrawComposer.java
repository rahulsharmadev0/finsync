package com.finsync.bsync_atm.ui.pages;

import java.util.UUID;

import org.zkoss.zk.ui.Component;
import org.zkoss.zk.ui.Executions;
import org.zkoss.zk.ui.event.Event;
import org.zkoss.zk.ui.select.SelectorComposer;
import org.zkoss.zk.ui.select.annotation.Listen;
import org.zkoss.zk.ui.select.annotation.Wire;
import org.zkoss.zul.Textbox;

import com.finsync.bsync_atm.logic.exception.AuthenticationException;
import com.finsync.bsync_atm.logic.exception.NetworkException;
import com.finsync.bsync_atm.logic.service.AtmSessionManager;
import com.finsync.bsync_atm.logic.service.GatewayGrpcClient;
import com.finsync.bsync_atm.logic.service.PinEncryptionService;
import com.finsync.bsync_atm.ui.macros.Numpad;
import com.finsync.bsync_atm.ui.util.AtmMessageBox;
import com.finsync.bankingsystem.gateway.grpc.atm.Amount;
import com.finsync.bankingsystem.gateway.grpc.atm.TransactionStatus;
import com.finsync.bankingsystem.gateway.grpc.atm.WithdrawRequest;
import com.finsync.bankingsystem.gateway.grpc.atm.WithdrawResponse;

/**
 * Withdrawal page composer - handles cash withdrawal operations.
 */
public class WithdrawComposer extends SelectorComposer<Component> {
	private static final long serialVersionUID = 1L;

	@Wire
	private Textbox amountBox;
	
	@Wire
	private Textbox pinBox;
	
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
			mainNumpad.setDynamicProperty("targetId", "amountBox");
		}
	}
	
	// Quick amount button handlers
	@Listen("onClick = #btn100")
	public void onAmount100(Event event) {
		amountBox.setValue("100");
	}
	
	@Listen("onClick = #btn200")
	public void onAmount200(Event event) {
		amountBox.setValue("200");
	}
	
	@Listen("onClick = #btn500")
	public void onAmount500(Event event) {
		amountBox.setValue("500");
	}
	
	@Listen("onClick = #btn1000")
	public void onAmount1000(Event event) {
		amountBox.setValue("1000");
	}
	
	@Listen("onClick = #btn2000")
	public void onAmount2000(Event event) {
		amountBox.setValue("2000");
	}
	
	@Listen("onClick = #btn5000")
	public void onAmount5000(Event event) {
		amountBox.setValue("5000");
	}
	
	@Listen("onClick = #amountBox; onFocus = #amountBox")
	public void onAmountBoxActivate(Event event) {
		if (mainNumpad != null) {
			mainNumpad.setDynamicProperty("targetId", "amountBox");
		}
	}
	
	@Listen("onClick = #pinBox; onFocus = #pinBox")
	public void onPinBoxActivate(Event event) {
		if (mainNumpad != null) {
			mainNumpad.setDynamicProperty("targetId", "pinBox");
		}
	}
	
	@Listen("onNumpadInput = #amountBox")
	public void onAmountInput(Event event) {
		String value = amountBox.getValue();
		String digitsOnly = value.replaceAll("[^0-9]", "");
		if (digitsOnly.length() > 10) {
			digitsOnly = digitsOnly.substring(0, 10);
		}
		amountBox.setValue(digitsOnly);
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
	
	@Listen("onClick = #withdrawBtn")
	public void onWithdraw(Event event) {
		String amountStr = amountBox.getValue();
		String pin = pinBox.getValue();
		
		// Validate inputs
		if (amountStr.isEmpty()) {
			AtmMessageBox.showError("Please enter withdrawal amount", "Invalid Input");
			return;
		}
		
		if (pin.isEmpty() || pin.length() != 4) {
			AtmMessageBox.showError("Please enter a valid 4-digit PIN", "Invalid PIN");
			return;
		}
		
		try {
			double amount = Double.parseDouble(amountStr);
			
			if (amount <= 0) {
				AtmMessageBox.showError("Amount must be greater than zero", "Invalid Amount");
				return;
			}
			
			if (amount % 100 != 0) {
				AtmMessageBox.showError("Amount must be in multiples of ₹100", "Invalid Amount");
				return;
			}
			
			// Confirm withdrawal
			AtmMessageBox.showConfirm(
				"Withdraw ₹" + String.format("%.2f", amount) + "?",
				"Confirm Withdrawal",
				evt -> {
					if (AtmMessageBox.ON_YES.equals(evt.getName())) {
						processWithdrawal(amount, pin);
					}
				}
			);
			
		} catch (NumberFormatException e) {
			AtmMessageBox.showError("Invalid amount format", "Error");
		}
	}
	
	private void processWithdrawal(double amount, String pin) {
		AtmSessionManager sessionManager = AtmSessionManager.getInstance();
		
		try {
			GatewayGrpcClient client = GatewayGrpcClient.getInstance();
			
			// Encrypt PIN
			String encryptedPin = PinEncryptionService.encryptPin(pin);
			
			// Create withdrawal request
			WithdrawRequest request = WithdrawRequest.newBuilder()
				.setSessionToken(sessionManager.getSessionToken())
				.setAmount(Amount.newBuilder()
					.setValue(amount)
					.setCurrency("INR")
					.build())
				.setEncryptedPin(encryptedPin)
				.setIdempotencyKey(UUID.randomUUID().toString())
				.build();
			
			// Call Gateway API
			WithdrawResponse response = client.withdraw(request);
			
			// Check transaction status
			if (response.getStatus() == TransactionStatus.APPROVED) {
				// Store transaction details in session for receipt
				sessionManager.setLastTransaction(response);
				
				// Clear sensitive data
				pinBox.setValue("");
				amountBox.setValue("");
				
				// Redirect to receipt page
				Executions.sendRedirect("receipt.zul");
			} else {
				AtmMessageBox.showError(
					"Withdrawal failed: " + response.getStatus().name(),
					"Transaction Failed"
				);
			}
			
		} catch (AuthenticationException e) {
			AtmMessageBox.showError("Authentication failed: " + e.getMessage(), "Error");
		} catch (NetworkException e) {
			AtmMessageBox.showError("Network error: " + e.getMessage(), "Error");
		} catch (Exception e) {
			AtmMessageBox.showError("Error processing withdrawal: " + e.getMessage(), "Error");
			e.printStackTrace();
		}
	}
	
	@Listen("onClick = #backBtn")
	public void onBack(Event event) {
		Executions.sendRedirect("main-menu.zul");
	}
}
