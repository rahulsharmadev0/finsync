package com.finsync.bsync_atm.ui.pages;

import org.zkoss.zk.ui.Component;
import org.zkoss.zk.ui.Executions;
import org.zkoss.zk.ui.event.Event;
import org.zkoss.zk.ui.select.SelectorComposer;
import org.zkoss.zk.ui.select.annotation.Listen;
import org.zkoss.zk.ui.select.annotation.VariableResolver;
import org.zkoss.zk.ui.select.annotation.Wire;
import org.zkoss.zk.ui.select.annotation.WireVariable;
import org.zkoss.zkplus.spring.DelegatingVariableResolver;
import org.zkoss.zul.Button;
import org.zkoss.zul.Label;
import org.zkoss.zul.Messagebox;
import com.finsync.bsync_atm.logic.service.IAtmSessionManager;
import com.finsync.bsync_atm.logic.service.GatewayGrpcClient;
import com.finsync.bsync_atm.ui.util.FormatUtil;
import com.finsync.bankingsystem.gateway.grpc.atm.AuthInitResponse;
import lombok.extern.slf4j.Slf4j;

/**
 * Main Menu (Dashboard) page composer - displays menu options after successful
 * authentication.
 * This serves as the central hub where users can select different ATM
 * operations.
 */
@Slf4j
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

	// Menu action buttons
	@Wire
	private Button depositBtn;

	@Wire
	private Button withdrawBtn;

	@Wire
	private Button transferBtn;

	@Wire
	private Button balanceBtn;

	@Wire
	private Button statementBtn;

	@Wire
	private Button pinChangeBtn;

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

		// Apply ATM capability restrictions to menu buttons
		applyCapabilityRestrictions();
	}

	/**
	 * Apply ATM capability restrictions to menu buttons.
	 * Disabled buttons are visually indicated and clicking shows a message.
	 */
	private void applyCapabilityRestrictions() {
		log.info("Applying ATM capability restrictions to main menu");

		// Deposit button
		if (depositBtn != null && !atmSessionManager.isDepositEnabled()) {
			depositBtn.setDisabled(true);
			depositBtn.setSclass("btn btn-disabled");
			log.info("Deposit disabled for this ATM");
		}

		// Withdrawal button
		if (withdrawBtn != null && !atmSessionManager.isWithdrawalEnabled()) {
			withdrawBtn.setDisabled(true);
			withdrawBtn.setSclass("btn btn-disabled");
			log.info("Withdrawal disabled for this ATM");
		}

		// Fund Transfer button
		if (transferBtn != null && !atmSessionManager.isFundTransferEnabled()) {
			transferBtn.setDisabled(true);
			transferBtn.setSclass("btn btn-disabled");
			log.info("Fund transfer disabled for this ATM");
		}

		// Balance Inquiry button
		if (balanceBtn != null && !atmSessionManager.isBalanceInquiryEnabled()) {
			balanceBtn.setDisabled(true);
			balanceBtn.setSclass("btn btn-disabled");
			log.info("Balance inquiry disabled for this ATM");
		}

		// Mini Statement button
		if (statementBtn != null && !atmSessionManager.isMiniStatementEnabled()) {
			statementBtn.setDisabled(true);
			statementBtn.setSclass("btn btn-disabled");
			log.info("Mini statement disabled for this ATM");
		}

		// PIN Change button
		if (pinChangeBtn != null && !atmSessionManager.isPinChangeEnabled()) {
			pinChangeBtn.setDisabled(true);
			pinChangeBtn.setSclass("btn btn-disabled");
			log.info("PIN change disabled for this ATM");
		}
	}

	@Listen("onClick = #depositBtn")
	public void onDeposit(Event event) {
		if (!atmSessionManager.isDepositEnabled()) {
			Messagebox.show("Cash deposit service is currently unavailable at this ATM.", 
				"Service Unavailable", Messagebox.OK, Messagebox.INFORMATION);
			return;
		}
		Executions.sendRedirect("deposit.zul");
	}

	@Listen("onClick = #withdrawBtn")
	public void onWithdraw(Event event) {
		if (!atmSessionManager.isWithdrawalEnabled()) {
			Messagebox.show("Cash withdrawal service is currently unavailable at this ATM.", 
				"Service Unavailable", Messagebox.OK, Messagebox.INFORMATION);
			return;
		}
		Executions.sendRedirect("withdraw.zul");
	}

	@Listen("onClick = #transferBtn")
	public void onTransfer(Event event) {
		if (!atmSessionManager.isFundTransferEnabled()) {
			Messagebox.show("Fund transfer service is currently unavailable at this ATM.", 
				"Service Unavailable", Messagebox.OK, Messagebox.INFORMATION);
			return;
		}
		Executions.sendRedirect("fund-transfer.zul");
	}

	@Listen("onClick = #balanceBtn")
	public void onBalanceInquiry(Event event) {
		if (!atmSessionManager.isBalanceInquiryEnabled()) {
			Messagebox.show("Balance inquiry service is currently unavailable at this ATM.", 
				"Service Unavailable", Messagebox.OK, Messagebox.INFORMATION);
			return;
		}
		Executions.sendRedirect("balance-inquiry.zul");
	}

	@Listen("onClick = #statementBtn")
	public void onStatement(Event event) {
		if (!atmSessionManager.isMiniStatementEnabled()) {
			Messagebox.show("Mini statement service is currently unavailable at this ATM.", 
				"Service Unavailable", Messagebox.OK, Messagebox.INFORMATION);
			return;
		}
		Executions.sendRedirect("mini-statement.zul");
	}

	@Listen("onClick = #pinChangeBtn")
	public void onPinChange(Event event) {
		if (!atmSessionManager.isPinChangeEnabled()) {
			Messagebox.show("PIN change service is currently unavailable at this ATM.", 
				"Service Unavailable", Messagebox.OK, Messagebox.INFORMATION);
			return;
		}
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

}
