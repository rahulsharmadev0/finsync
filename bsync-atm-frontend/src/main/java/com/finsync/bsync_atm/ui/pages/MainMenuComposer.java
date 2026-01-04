package com.finsync.bsync_atm.ui.pages;

import org.springframework.beans.factory.annotation.Autowired;
import org.zkoss.zk.ui.Component;
import org.zkoss.zk.ui.Executions;
import org.zkoss.zk.ui.event.Event;
import org.zkoss.zk.ui.select.SelectorComposer;
import org.zkoss.zk.ui.select.annotation.Listen;
import org.zkoss.zk.ui.select.annotation.Wire;
import org.zkoss.zk.ui.select.annotation.VariableResolver;
import org.zkoss.zk.ui.select.annotation.WireVariable;
import org.zkoss.zkplus.spring.DelegatingVariableResolver;
import org.zkoss.zul.Button;
import org.zkoss.zul.Label;

import com.finsync.bsync_atm.logic.service.IAtmSessionManager;
import com.finsync.bsync_atm.logic.service.GatewayGrpcClient;
import com.finsync.bsync_atm.ui.util.AtmMessageBox;
import com.finsync.bsync_atm.ui.util.FormatUtil;
import com.finsync.bankingsystem.gateway.grpc.atm.AuthInitResponse;
import com.finsync.bankingsystem.gateway.grpc.atm.EndSessionRequest;

/**
 * Main Menu (Dashboard) page composer - displays menu options after successful
 * authentication.
 * This serves as the central hub where users can select different ATM
 * operations.
 */
@VariableResolver(DelegatingVariableResolver.class)
public class MainMenuComposer extends SelectorComposer<Component> {
	private static final long serialVersionUID = 1L;

	@Wire
	private Label welcomeLabel;

	@Wire
	private Label accountNumberLabel;

	@Wire
	private Label cardInfoLabel;

	@Wire
	private Button showBalanceBtn;

	@Wire
	private Label balanceLabel;

	@Wire
	private org.zkoss.zul.Window self; // Wire the root window implicit object

	@WireVariable
	private IAtmSessionManager atmSessionManager;

	@WireVariable
	private GatewayGrpcClient gatewayGrpcClient;

	@Override
	public void doAfterCompose(Component comp) throws Exception {
		super.doAfterCompose(comp);

		// Check if user is authenticated

		if (!atmSessionManager.isAuthenticated()) {
			// User not authenticated, redirect to login
			Executions.sendRedirect("virtual-card-login.zul");
			return;
		}

		// Get user information from auth response
		AuthInitResponse authResponse = atmSessionManager.getAuthResponse();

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
		Executions.sendRedirect("mini-statement.zul");
	}

	@Listen("onClick = #pinChangeBtn")
	public void onPinChange(Event event) {
		Executions.sendRedirect("pin-change.zul");
	}

	@Listen("onClick = #showBalanceBtn")
	public void onShowBalance(Event event) {
		String currentBalanceText = balanceLabel.getValue();
		if (!currentBalanceText.contains("*")) {
			hideBalance();
			return;
		}

		Double cachedBalance = atmSessionManager.getCachedBalance();
		if (cachedBalance != null) {
			showBalance(cachedBalance);
			return;
		}

		// If balance is not cached, redirect to balance inquiry page
		Executions.sendRedirect("balance-inquiry.zul");
	}

	private void showBalance(double amount) {
		if (balanceLabel != null) {
			balanceLabel.setValue(FormatUtil.formatAmount(amount));
		}
		updateShowBalanceButton("Hide Balance");
	}

	private void hideBalance() {
		if (balanceLabel != null) {
			balanceLabel.setValue("₹ *******");
		}

		updateShowBalanceButton("Show Balance");
	}

	private void updateShowBalanceButton(String label) {
		if (showBalanceBtn != null) {
			showBalanceBtn.setLabel(label);
		}
	}

	private void performLogout() {
		String token = atmSessionManager.getSessionToken();

		if (token != null && !token.isEmpty()) {
			try {
				EndSessionRequest request = EndSessionRequest.newBuilder()
						.setSessionToken(token)
						.build();
				gatewayGrpcClient.endSession(request);
			} catch (Exception e) {
				// Log error but proceed with local logout
				e.printStackTrace();
			}
		}

		// Clear local session and redirect
		atmSessionManager.clearSession();
		Executions.sendRedirect("select-language.zul");
	}
}
