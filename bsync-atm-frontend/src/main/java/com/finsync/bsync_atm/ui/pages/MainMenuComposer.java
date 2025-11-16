package com.finsync.bsync_atm.ui.pages;

import org.zkoss.zk.ui.Component;
import org.zkoss.zk.ui.Executions;
import org.zkoss.zk.ui.event.Event;
import org.zkoss.zk.ui.select.SelectorComposer;
import org.zkoss.zk.ui.select.annotation.Listen;
import org.zkoss.zk.ui.select.annotation.Wire;
import org.zkoss.zul.Label;
import org.zkoss.zul.Messagebox;

import com.finsync.bsync_atm.logic.exception.AuthenticationException;
import com.finsync.bsync_atm.logic.exception.NetworkException;
import com.finsync.bsync_atm.logic.service.AtmSessionManager;
import com.finsync.bsync_atm.logic.service.GatewayGrpcClient;
import com.finsync.bankingsystem.gateway.grpc.atm.AuthInitResponse;
import com.finsync.bankingsystem.gateway.grpc.atm.BalanceRequest;
import com.finsync.bankingsystem.gateway.grpc.atm.BalanceResponse;

/**
 * Main Menu (Dashboard) page composer - displays menu options after successful authentication.
 * This serves as the central hub where users can select different ATM operations.
 */
public class MainMenuComposer extends SelectorComposer<Component> {
	private static final long serialVersionUID = 1L;

	@Wire
	private Label welcomeLabel;
	
	@Wire
	private Label accountNumberLabel;
	
	@Wire
	private Label cardInfoLabel;
	
	@Wire
	private Label balanceLabel;

	@Override
	public void doAfterCompose(Component comp) throws Exception {
		super.doAfterCompose(comp);
		
		// Check if user is authenticated
		AtmSessionManager sessionManager = AtmSessionManager.getInstance();
		
		if (!sessionManager.isAuthenticated()) {
			// User not authenticated, redirect to login
			Executions.sendRedirect("virtual-card-login.zul");
			return;
		}
		
		// Get user information from auth response
		AuthInitResponse authResponse = sessionManager.getAuthResponse();
		
		if (authResponse != null) {
			// Update UI with user information
			if (welcomeLabel != null) {
				welcomeLabel.setValue("Welcome, " + authResponse.getCardHolderName());
			}
			
			if (accountNumberLabel != null) {
				accountNumberLabel.setValue("Account: " + authResponse.getAccountNumber());
			}
			
			if (cardInfoLabel != null) {
				cardInfoLabel.setValue("Card: " + authResponse.getMaskedCardNumber());
			}
		}
	}
	
	@Listen("onClick = #depositBtn")
	public void onDeposit(Event event) {
		Executions.sendRedirect("deposit.zul");
	}
	
	@Listen("onClick = #withdrawBtn")
	public void onWithdraw(Event event) {
		Executions.sendRedirect("withdraw.zul");
	}
	
	@Listen("onClick = #transferBtn")
	public void onTransfer(Event event) {
		Executions.sendRedirect("fund-transfer.zul");
	}
	
	@Listen("onClick = #balanceBtn")
	public void onBalanceInquiry(Event event) {
		Executions.sendRedirect("balance-inquiry.zul");
	}
	
	@Listen("onClick = #statementBtn")
	public void onStatement(Event event) {
		Messagebox.show("Bank Statement feature coming soon!", "Info", Messagebox.OK, Messagebox.INFORMATION);
	}
	
	@Listen("onClick = #pinChangeBtn")
	public void onPinChange(Event event) {
		Executions.sendRedirect("pin-change.zul");
	}
	
	@Listen("onClick = #showBalanceBtn")
	public void onShowBalance(Event event) {
		AtmSessionManager sessionManager = AtmSessionManager.getInstance();
		String encryptedPin = sessionManager.getEncryptedPin();
		
		if (encryptedPin == null || encryptedPin.isEmpty()) {
			Messagebox.show("Please authenticate again to view balance", "Error", Messagebox.OK, Messagebox.ERROR);
			return;
		}
		
		try {
			GatewayGrpcClient client = GatewayGrpcClient.getInstance();
			
			// Create balance request
			BalanceRequest request = BalanceRequest.newBuilder()
				.setSessionToken(sessionManager.getSessionToken())
				.setEncryptedPin(encryptedPin)
				.build();
			
			// Call Gateway API
			BalanceResponse response = client.getBalance(request);
			
			// Update balance label
			if (balanceLabel != null && response.hasAvailableBalance()) {
				balanceLabel.setValue("₹ " + String.format("%.2f", response.getAvailableBalance().getValue()));
			}
			
		} catch (AuthenticationException e) {
			Messagebox.show("Authentication failed: " + e.getMessage(), "Error", Messagebox.OK, Messagebox.ERROR);
		} catch (NetworkException e) {
			Messagebox.show("Network error: " + e.getMessage(), "Error", Messagebox.OK, Messagebox.ERROR);
		} catch (Exception e) {
			Messagebox.show("Error fetching balance: " + e.getMessage(), "Error", Messagebox.OK, Messagebox.ERROR);
			e.printStackTrace();
		}
	}
}
