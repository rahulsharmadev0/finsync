package com.finsync.bsync_atm.ui.pages;

import java.text.SimpleDateFormat;
import java.util.Date;

import org.zkoss.zk.ui.Component;
import org.zkoss.zk.ui.Executions;
import org.zkoss.zk.ui.event.Event;
import org.zkoss.zk.ui.select.SelectorComposer;
import org.zkoss.zk.ui.select.annotation.Listen;
import org.zkoss.zk.ui.select.annotation.Wire;
import org.zkoss.zul.Label;
import org.zkoss.zul.Messagebox;
import org.zkoss.zul.Row;

import com.finsync.bsync_atm.logic.service.AtmSessionManager;
import com.finsync.bankingsystem.gateway.grpc.atm.DepositResponse;
import com.finsync.bankingsystem.gateway.grpc.atm.TransferResponse;
import com.finsync.bankingsystem.gateway.grpc.atm.WithdrawResponse;

/**
 * Receipt page composer - displays transaction receipt after successful transaction.
 */
public class ReceiptComposer extends SelectorComposer<Component> {
	private static final long serialVersionUID = 1L;

	@Wire
	private Label transactionTypeLabel;
	
	@Wire
	private Label transactionIdLabel;
	
	@Wire
	private Label dateTimeLabel;
	
	@Wire
	private Label amountLabel;
	
	@Wire
	private Label accountLabel;
	
	@Wire
	private Label balanceLabel;
	
	@Wire
	private Row accountRow;
	
	@Wire
	private Row balanceRow;
	
	@Override
	public void doAfterCompose(Component comp) throws Exception {
		super.doAfterCompose(comp);
		
		// Check authentication
		AtmSessionManager sessionManager = AtmSessionManager.getInstance();
		if (!sessionManager.isAuthenticated()) {
			Executions.sendRedirect("virtual-card-login.zul");
			return;
		}
		
		// Get last transaction
		Object transaction = sessionManager.getLastTransaction();
		
		if (transaction == null) {
			Messagebox.show("No transaction found", "Error", Messagebox.OK, Messagebox.ERROR,
				evt -> Executions.sendRedirect("main-menu.zul"));
			return;
		}
		
		// Display transaction details based on type
		if (transaction instanceof WithdrawResponse) {
			displayWithdrawalReceipt((WithdrawResponse) transaction);
		} else if (transaction instanceof DepositResponse) {
			displayDepositReceipt((DepositResponse) transaction);
		} else if (transaction instanceof TransferResponse) {
			displayTransferReceipt((TransferResponse) transaction);
		}
	}
	
	private void displayWithdrawalReceipt(WithdrawResponse response) {
		if (transactionTypeLabel != null) {
			transactionTypeLabel.setValue("Cash Withdrawal");
		}
		
		if (transactionIdLabel != null) {
			transactionIdLabel.setValue(response.getTransactionId());
		}
		
		if (dateTimeLabel != null) {
			dateTimeLabel.setValue(formatTimestamp(response.getTimestamp()));
		}
		
		if (amountLabel != null && response.hasWithdrawnAmount()) {
			amountLabel.setValue("₹ " + String.format("%.2f", response.getWithdrawnAmount().getValue()));
		}
		
		if (accountLabel != null) {
			accountLabel.setValue(response.getAccountNumber());
		}
		
		if (balanceLabel != null && response.hasBalance()) {
			balanceLabel.setValue("₹ " + String.format("%.2f", response.getBalance().getValue()));
		}
	}
	
	private void displayDepositReceipt(DepositResponse response) {
		if (transactionTypeLabel != null) {
			transactionTypeLabel.setValue("Cash Deposit");
		}
		
		if (transactionIdLabel != null) {
			transactionIdLabel.setValue(response.getTransactionId());
		}
		
		if (dateTimeLabel != null) {
			dateTimeLabel.setValue(formatTimestamp(response.getTimestamp()));
		}
		
		if (amountLabel != null && response.hasDepositAmount()) {
			amountLabel.setValue("₹ " + String.format("%.2f", response.getDepositAmount().getValue()));
		}
		
		if (accountLabel != null) {
			accountLabel.setValue(response.getAccountNumber());
		}
		
		if (balanceLabel != null && response.hasBalance()) {
			balanceLabel.setValue("₹ " + String.format("%.2f", response.getBalance().getValue()));
		}
	}
	
	private void displayTransferReceipt(TransferResponse response) {
		if (transactionTypeLabel != null) {
			transactionTypeLabel.setValue("Fund Transfer");
		}
		
		if (transactionIdLabel != null) {
			transactionIdLabel.setValue(response.getTransactionId());
		}
		
		if (dateTimeLabel != null) {
			dateTimeLabel.setValue(formatTimestamp(response.getTimestamp()));
		}
		
		if (amountLabel != null && response.hasTransferredAmount()) {
			amountLabel.setValue("₹ " + String.format("%.2f", response.getTransferredAmount().getValue()));
		}
		
		if (accountLabel != null) {
			// For transfer, show both sender and recipient
			accountLabel.setValue(
				"From: " + response.getSenderAccount() + 
				"\nTo: " + response.getRecipientAccount()
			);
		}
		
		if (balanceLabel != null && response.hasBalance()) {
			balanceLabel.setValue("₹ " + String.format("%.2f", response.getBalance().getValue()));
		}
	}
	
	private String formatTimestamp(long timestamp) {
		SimpleDateFormat sdf = new SimpleDateFormat("dd MMM yyyy, hh:mm:ss a");
		return sdf.format(new Date(timestamp));
	}
	
	@Listen("onClick = #printBtn")
	public void onPrint(Event event) {
		Messagebox.show("Print functionality will be available soon", "Info", Messagebox.OK, Messagebox.INFORMATION);
	}
	
	@Listen("onClick = #doneBtn")
	public void onDone(Event event) {
		// Clear last transaction
		AtmSessionManager.getInstance().setLastTransaction(null);
		
		// Redirect to main menu
		Executions.sendRedirect("main-menu.zul");
	}
}
