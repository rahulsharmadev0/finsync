package com.finsync.bsync_atm.ui.pages;

import java.util.List;

import org.zkoss.zk.ui.Component;
import org.zkoss.zk.ui.Executions;
import org.zkoss.zk.ui.event.Event;
import org.zkoss.zk.ui.select.annotation.Listen;
import org.zkoss.zk.ui.select.annotation.Wire;
import org.zkoss.zul.Combobox;
import org.zkoss.zul.Listbox;
import org.zkoss.zul.Listcell;
import org.zkoss.zul.Listitem;
import org.zkoss.zul.ListitemRenderer;
import org.zkoss.zul.Textbox;
import org.zkoss.zul.Vbox;

import com.finsync.bsync_atm.ui.util.AtmMessageBox;
import com.finsync.bsync_atm.ui.util.FormatUtil;
import com.finsync.bankingsystem.gateway.grpc.atm.MiniStatementResponse;
import com.finsync.bankingsystem.gateway.grpc.atm.MiniStatementTransaction;

/**
 * Mini Statement page composer - displays transaction history after PIN
 * verification.
 */
public class MiniStatementComposer extends TransactionComposer {
    private static final long serialVersionUID = 1L;

    @Wire
    private Textbox pinBox;

    @Wire
    private Vbox pinInputSection;

    @Wire
    private Vbox statementDisplaySection;

    @Wire
    private Listbox transactionList;

    @Wire
    private Combobox daysSelector;

    @Override
    public void doAfterComposeAuthenticated(Component comp) throws Exception {
        // Set initial numpad target
        setNumpadTarget("pinBox");

        if (transactionList != null) {
            transactionList.setItemRenderer(new TransactionListitemRenderer());
        }
    }

    @Listen("onClick = #pinBox; onFocus = #pinBox")
    public void onPinBoxActivate(Event event) {
        setNumpadTarget("pinBox");
    }

    @Listen("onNumpadInput = #pinBox")
    public void onPinInput(Event event) {
        String value = pinBox.getValue();
        String digitsOnly = FormatUtil.cleanDigits(value);
        if (digitsOnly.length() > 4) {
            digitsOnly = digitsOnly.substring(0, 4);
        }
        pinBox.setValue(digitsOnly);
    }

    @Listen("onClick = #getStatementBtn")
    public void onGetStatement(Event event) {
        String pin = pinBox.getValue();

        // Validate PIN
        if (pin.isEmpty() || pin.length() != 4) {
            AtmMessageBox.showError("Please enter a valid 4-digit PIN", "Invalid PIN");
            return;
        }

        // Process statement request
        fetchMiniStatement(pin, getDaysAgoFromSelector());
    }

    @Listen("onSelect = #daysSelector")
    public void onDaysChange(Event event) {
        // Refresh logic if needed in future
    }

    private int getDaysAgoFromSelector() {
        if (daysSelector != null && daysSelector.getSelectedItem() != null) {
            String val = daysSelector.getSelectedItem().getValue();
            try {
                return Integer.parseInt(val);
            } catch (NumberFormatException e) {
                return 30; // default
            }
        }
        return 30;
    }

    private void fetchMiniStatement(String pin, int daysAgo) {
        executeTransaction(() -> {
            try {
                // Encrypt PIN
                String encryptedPin = encryptPin(pin);

                // Call Gateway API
                MiniStatementResponse response = gatewayGrpcClient.getMiniStatement(
                        atmSessionManager.getSessionToken(),
                        encryptedPin,
                        daysAgo);

                // Display statement
                displayStatement(response);

                // Clear PIN
                pinBox.setValue("");

            } catch (Exception e) {
                throw new RuntimeException(e);
            }
        });
    }

    private void displayStatement(MiniStatementResponse response) {
        // Hide PIN section
        if (pinInputSection != null)
            pinInputSection.setVisible(false);
        if (statementDisplaySection != null)
            statementDisplaySection.setVisible(true);

        // Render list
        if (transactionList != null) {
            List<MiniStatementTransaction> txns = response.getTransactionsList();
            org.zkoss.zul.ListModelList<MiniStatementTransaction> model = new org.zkoss.zul.ListModelList<>(txns);
            transactionList.setModel(model);
        }
    }

    /**
     * Custom ListitemRenderer for MiniStatementTransaction
     */
    public static class TransactionListitemRenderer implements ListitemRenderer<MiniStatementTransaction> {
        @Override
        public void render(Listitem item, MiniStatementTransaction txn, int index) throws Exception {
            // Date
            // Date
            new Listcell(txn.getDate()).setParent(item);

            // Description
            new Listcell(txn.getNarration()).setParent(item);

            // Amount
            Listcell amountCell = new Listcell(FormatUtil.formatAmount(txn.getAmount().getValue()));
            if ("CREDIT".equalsIgnoreCase(txn.getTransactionType())) {
                amountCell.setStyle("color: green;");
            } else {
                amountCell.setStyle("color: red;");
            }
            amountCell.setParent(item);

            // Ref No
            new Listcell(txn.getReferenceNumber()).setParent(item);
        }
    }

    @Listen("onClick = #printBtn")
    public void onPrint(Event event) {
        AtmMessageBox.showInfo("Printing receipt...", "Print");
    }

    @Listen("onClick = #backBtn")
    public void onBack(Event event) {
        Executions.sendRedirect("main-menu.zul");
    }
}
