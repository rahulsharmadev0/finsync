package com.finsync.bsync_atm.ui.pages;

import java.text.SimpleDateFormat;
import java.util.Date;
import java.util.List;

import org.zkoss.zk.ui.Component;
import org.zkoss.zk.ui.Executions;
import org.zkoss.zk.ui.event.Event;
import org.zkoss.zk.ui.select.SelectorComposer;
import org.zkoss.zk.ui.select.annotation.Listen;
import org.zkoss.zk.ui.select.annotation.Wire;
import org.zkoss.zul.Hbox;
import org.zkoss.zul.Label;
import org.zkoss.zul.Listbox;
import org.zkoss.zul.Listcell;
import org.zkoss.zul.Listitem;
import org.zkoss.zul.Textbox;
import org.zkoss.zul.Vbox;

import com.finsync.bsync_atm.logic.exception.AuthenticationException;
import com.finsync.bsync_atm.logic.exception.NetworkException;
import com.finsync.bsync_atm.logic.service.AtmSessionManager;
import com.finsync.bsync_atm.logic.service.GatewayGrpcClient;
import com.finsync.bsync_atm.logic.service.PinEncryptionService;
import com.finsync.bsync_atm.ui.macros.Numpad;
import com.finsync.bsync_atm.ui.util.AtmMessageBox;
import com.finsync.bsync_atm.ui.util.FormatUtil;
import com.finsync.bankingsystem.gateway.grpc.atm.MiniStatementRequest;
import com.finsync.bankingsystem.gateway.grpc.atm.MiniStatementResponse;
import com.finsync.bankingsystem.gateway.grpc.atm.MiniStatementTransaction;

/**
 * Mini Statement page composer - displays transaction history after PIN
 * verification.
 */
public class MiniStatementComposer extends SelectorComposer<Component> {
    private static final long serialVersionUID = 1L;

    @Wire
    private Textbox pinBox;

    @Wire
    private Hbox backBtn;

    @Wire
    private Numpad mainNumpad;

    @Wire
    private Vbox pinInputSection;

    @Wire
    private Vbox statementDisplaySection;

    @Wire
    private Listbox transactionList;

    @Wire
    private Label accountNumberLabel;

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
            mainNumpad.setDynamicProperty("targetId", "pinBox");
        }
    }

    @Listen("onClick = #pinBox; onFocus = #pinBox")
    public void onPinBoxActivate(Event event) {
        if (mainNumpad != null) {
            mainNumpad.setDynamicProperty("targetId", "pinBox");
        }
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

    @Listen("onClick = #getStatementBtn")
    public void onGetStatement(Event event) {
        String pin = pinBox.getValue();

        // Validate PIN
        if (pin.isEmpty() || pin.length() != 4) {
            AtmMessageBox.showError("Please enter a valid 4-digit PIN", "Invalid PIN");
            return;
        }

        fetchMiniStatement(pin);
    }

    private void fetchMiniStatement(String pin) {
        AtmSessionManager sessionManager = AtmSessionManager.getInstance();

        try {
            GatewayGrpcClient client = GatewayGrpcClient.getInstance();

            // Encrypt PIN
            String encryptedPin = PinEncryptionService.encryptPin(pin);

            // Create request
            MiniStatementRequest request = MiniStatementRequest.newBuilder()
                    .setSessionToken(sessionManager.getSessionToken())
                    .setEncryptedPin(encryptedPin)
                    .build();

            // Call Gateway API
            MiniStatementResponse response = client.getMiniStatement(request);

            if (response != null) {
                displayStatement(response);
                pinBox.setValue("");
            }

        } catch (AuthenticationException e) {
            AtmMessageBox.showError("Authentication failed: " + e.getMessage(), "Error");
        } catch (NetworkException e) {
            AtmMessageBox.showError("Network error: " + e.getMessage(), "Error");
        } catch (Exception e) {
            AtmMessageBox.showError("Error fetching statement: " + e.getMessage(), "Error");
            e.printStackTrace();
        }
    }

    private void displayStatement(MiniStatementResponse response) {
        // Populate transaction list
        transactionList.getItems().clear();
        List<MiniStatementTransaction> transactions = response.getTransactionsList();

        if (transactions.isEmpty()) {
            AtmMessageBox.showInfo("No transactions found.", "Info");
        } else {
            for (MiniStatementTransaction txn : transactions) {
                Listitem item = new Listitem();

                // Date
                item.appendChild(new Listcell(txn.getDate()));

                // Narration
                item.appendChild(new Listcell(txn.getNarration()));

                // Reference Number
                item.appendChild(new Listcell(txn.getReferenceNumber()));

                // Amount (Styled)
                String amountStr = FormatUtil.formatAmount(Math.abs(txn.getAmount().getValue()));
                Listcell amountCell = new Listcell();

                if ("DR".equalsIgnoreCase(txn.getTransactionType())) {
                    amountCell.setLabel("- " + amountStr);
                    amountCell.setStyle("color: #FF5252; font-weight: bold;"); // Red for Debit
                } else {
                    amountCell.setLabel("+ " + amountStr);
                    amountCell.setStyle("color: #4CAF50; font-weight: bold;"); // Green for Credit
                }
                item.appendChild(amountCell);

                // Balance
                String balanceStr = FormatUtil.formatAmount(txn.getBalance().getValue());
                item.appendChild(new Listcell(balanceStr));

                transactionList.appendChild(item);
            }
        }

        if (accountNumberLabel != null && AtmSessionManager.getInstance().getAuthResponse() != null) {
            accountNumberLabel
                    .setValue("Account: " + AtmSessionManager.getInstance().getAuthResponse().getAccountNumber());
        }

        // Toggle Visibility
        if (pinInputSection != null)
            pinInputSection.setVisible(false);
        if (statementDisplaySection != null)
            statementDisplaySection.setVisible(true);
    }

    @Listen("onClick = #printBtn")
    public void onPrint(Event event) {
        AtmMessageBox.showInfo("Statement printed successfully (PDF download simulation).", "Print Statement");
    }

    @Listen("onClick = #backBtn")
    public void onBack(Event event) {
        Executions.sendRedirect("main-menu.zul");
    }
}
