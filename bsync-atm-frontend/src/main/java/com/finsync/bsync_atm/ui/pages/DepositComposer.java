package com.finsync.bsync_atm.ui.pages;

import java.util.UUID;

import org.zkoss.zk.ui.Component;
import org.zkoss.zk.ui.Executions;
import org.zkoss.zk.ui.event.Event;
import org.zkoss.zk.ui.select.SelectorComposer;
import org.zkoss.zk.ui.select.annotation.Listen;
import org.zkoss.zk.ui.select.annotation.Wire;
import org.zkoss.zul.Messagebox;
import org.zkoss.zul.Textbox;

import com.finsync.bsync_atm.logic.exception.AuthenticationException;
import com.finsync.bsync_atm.logic.exception.NetworkException;
import com.finsync.bsync_atm.logic.service.AtmSessionManager;
import com.finsync.bsync_atm.logic.service.GatewayGrpcClient;
import com.finsync.bsync_atm.logic.service.PinEncryptionService;
import com.finsync.bsync_atm.ui.macros.Numpad;
import com.finsync.bankingsystem.gateway.grpc.atm.Amount;
import com.finsync.bankingsystem.gateway.grpc.atm.DepositRequest;
import com.finsync.bankingsystem.gateway.grpc.atm.DepositResponse;
import com.finsync.bankingsystem.gateway.grpc.atm.TransactionStatus;

/**
 * Deposit page composer - handles cash deposit operations.
 */
public class DepositComposer extends SelectorComposer<Component> {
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
	
	@Listen("onClick = #depositBtn")
	public void onDeposit(Event event) {
		String amountStr = amountBox.getValue();
		String pin = pinBox.getValue();
		
		// Validate inputs
		if (amountStr.isEmpty()) {
			Messagebox.show("Please enter deposit amount", "Invalid Input", Messagebox.OK, Messagebox.ERROR);
			return;
		}
		
		if (pin.isEmpty() || pin.length() != 4) {
			Messagebox.show("Please enter a valid 4-digit PIN", "Invalid PIN", Messagebox.OK, Messagebox.ERROR);
			return;
		}
		
		try {
			double amount = Double.parseDouble(amountStr);
			
			if (amount <= 0) {
				Messagebox.show("Amount must be greater than zero", "Invalid Amount", Messagebox.OK, Messagebox.ERROR);
				return;
			}
			
			// Confirm deposit
			Messagebox.show(
				"Deposit ₹" + String.format("%.2f", amount) + "?",
				"Confirm Deposit",
				Messagebox.YES | Messagebox.NO,
				Messagebox.QUESTION,
				evt -> {
					if (Messagebox.ON_YES.equals(evt.getName())) {
						processDeposit(amount, pin);
					}
				}
			);
			
		} catch (NumberFormatException e) {
			Messagebox.show("Invalid amount format", "Error", Messagebox.OK, Messagebox.ERROR);
		}
	}
	
	private void processDeposit(double amount, String pin) {
		AtmSessionManager sessionManager = AtmSessionManager.getInstance();
		
		try {
			GatewayGrpcClient client = GatewayGrpcClient.getInstance();
			
			// Encrypt PIN
			String encryptedPin = PinEncryptionService.encryptPin(pin);
			
			// Create deposit request
			DepositRequest request = DepositRequest.newBuilder()
				.setSessionToken(sessionManager.getSessionToken())
				.setAmount(Amount.newBuilder()
					.setValue(amount)
					.setCurrency("INR")
					.build())
				.setEncryptedPin(encryptedPin)
				.setIdempotencyKey(UUID.randomUUID().toString())
				.build();
			
			// Call Gateway API
			DepositResponse response = client.deposit(request);
			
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
				Messagebox.show(
					"Deposit failed: " + response.getStatus().name(),
					"Transaction Failed",
					Messagebox.OK,
					Messagebox.ERROR
				);
			}
			
		} catch (AuthenticationException e) {
			Messagebox.show("Authentication failed: " + e.getMessage(), "Error", Messagebox.OK, Messagebox.ERROR);
		} catch (NetworkException e) {
			Messagebox.show("Network error: " + e.getMessage(), "Error", Messagebox.OK, Messagebox.ERROR);
		} catch (Exception e) {
			Messagebox.show("Error processing deposit: " + e.getMessage(), "Error", Messagebox.OK, Messagebox.ERROR);
			e.printStackTrace();
		}
	}
	
	@Listen("onClick = #backBtn")
	public void onBack(Event event) {
		Executions.sendRedirect("main-menu.zul");
	}
}
