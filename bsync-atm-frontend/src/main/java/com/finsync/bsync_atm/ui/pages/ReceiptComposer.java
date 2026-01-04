package com.finsync.bsync_atm.ui.pages;

import java.text.SimpleDateFormat;
import java.util.Date;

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
import org.zkoss.zul.Label;
import org.zkoss.zul.Row;

import com.finsync.bsync_atm.logic.service.IAtmSessionManager;
import com.finsync.bsync_atm.ui.util.AtmMessageBox;
import com.finsync.bsync_atm.ui.util.FormatUtil;
import com.finsync.bankingsystem.gateway.grpc.atm.DepositResponse;
import com.finsync.bankingsystem.gateway.grpc.atm.TransferResponse;
import com.finsync.bankingsystem.gateway.grpc.atm.WithdrawResponse;

/**
 * Receipt page composer - displays transaction receipt after successful
 * transaction.
 * Forces re-compile.
 */
@VariableResolver(DelegatingVariableResolver.class)
public class ReceiptComposer extends SelectorComposer<Component> {
	private static final long serialVersionUID = 1L;

	@WireVariable
	private IAtmSessionManager atmSessionManager;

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
		if (!atmSessionManager.isAuthenticated()) {
			Executions.sendRedirect("virtual-card-login.zul");
			return;
		}

		// Get last transaction
		Object transaction = atmSessionManager.getLastTransaction();

		if (transaction == null) {
			AtmMessageBox.show("No transaction found", "Error", AtmMessageBox.OK, AtmMessageBox.ERROR,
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
			amountLabel.setValue(FormatUtil.formatAmount(response.getWithdrawnAmount().getValue()));
		}

		if (accountLabel != null) {
			accountLabel.setValue(response.getAccountNumber());
		}

		if (balanceLabel != null && response.hasBalance()) {
			balanceLabel.setValue(FormatUtil.formatAmount(response.getBalance().getValue()));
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
			amountLabel.setValue(FormatUtil.formatAmount(response.getDepositAmount().getValue()));
		}

		if (accountLabel != null) {
			accountLabel.setValue(response.getAccountNumber());
		}

		if (balanceLabel != null && response.hasBalance()) {
			balanceLabel.setValue(FormatUtil.formatAmount(response.getBalance().getValue()));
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
			amountLabel.setValue(FormatUtil.formatAmount(response.getTransferredAmount().getValue()));
		}

		if (accountLabel != null) {
			// For transfer, show both sender and recipient
			accountLabel.setValue(
					"From: " + response.getSenderAccount() +
							"\nTo: " + response.getRecipientAccount());
		}

		if (balanceLabel != null && response.hasBalance()) {
			balanceLabel.setValue(FormatUtil.formatAmount(response.getBalance().getValue()));
		}
	}

	private String formatTimestamp(long timestamp) {
		SimpleDateFormat sdf = new SimpleDateFormat("dd MMM yyyy, hh:mm:ss a");
		return sdf.format(new Date(timestamp));
	}

	@Listen("onClick = #printBtn")
	public void onPrint(Event event) {
		AtmMessageBox.showInfo("Print functionality will be available soon", "Info");
	}

	@Listen("onClick = #doneBtn")
	public void onDone(Event event) {
		// Clear last transaction
		atmSessionManager.setLastTransaction(null);

		// Redirect to main menu
		Executions.sendRedirect("main-menu.zul");
	}
}
