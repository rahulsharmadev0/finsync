package com.finsync.bsync_atm.ui.pages;

import java.util.List;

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
import org.zkoss.zul.Combobox;
import org.zkoss.zul.Hbox;
import org.zkoss.zul.Label;
import org.zkoss.zul.Listbox;
import org.zkoss.zul.Listcell;
import org.zkoss.zul.Listitem;
import org.zkoss.zul.ListitemRenderer;
import org.zkoss.zul.ListModelList;
import org.zkoss.zul.Textbox;
import org.zkoss.zul.Vbox;

import com.finsync.bsync_atm.logic.exception.AuthenticationException;
import com.finsync.bsync_atm.logic.exception.NetworkException;
import com.finsync.bsync_atm.logic.service.IAtmSessionManager;
import com.finsync.bsync_atm.logic.service.GatewayGrpcClient;
import com.finsync.bsync_atm.logic.service.PinEncryptionService;
import com.finsync.bsync_atm.ui.macros.Numpad;
import com.finsync.bsync_atm.ui.util.AtmMessageBox;
import com.finsync.bsync_atm.ui.util.FormatUtil;
import com.finsync.bankingsystem.gateway.grpc.atm.MiniStatementResponse;
import com.finsync.bankingsystem.gateway.grpc.atm.MiniStatementTransaction;

/**
 * Mini Statement page composer - displays transaction history after PIN
 * verification.
 */
@VariableResolver(DelegatingVariableResolver.class)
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

    @WireVariable
    private IAtmSessionManager atmSessionManager;

    @WireVariable
    private GatewayGrpcClient gatewayGrpcClient;

    @WireVariable
    private PinEncryptionService pinEncryptionService;

    @Wire
    private Combobox daysSelector;

    @Override
    public void doAfterCompose(Component comp) throws Exception {
        super.doAfterCompose(comp);

        // Check authentication
        if (!atmSessionManager.isAuthenticated()) {
            Executions.sendRedirect("virtual-card-login.zul");
            return;
        }

        // Set initial numpad target
        if (mainNumpad != null) {
            mainNumpad.setDynamicProperty("targetId", "pinBox");
        }

        // Set item renderer for transactions
        if (transactionList != null) {
            transactionList.setItemRenderer(new TransactionListitemRenderer());
        }

        // Set default selection to "Last 30 Days" (index 1)
        if (daysSelector != null) {
            daysSelector.setSelectedIndex(1);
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

        int daysAgo = getDaysAgoFromSelector();
        fetchMiniStatement(pin, daysAgo);
    }

    @Listen("onChange = #daysSelector")
    public void onDaysChange(Event event) {
        // User selected a new date range - could trigger auto-refresh if PIN already
        // entered
        // For now, just logging the change
    }

    private int getDaysAgoFromSelector() {
        if (daysSelector != null && daysSelector.getSelectedItem() != null) {
            try {
                return Integer.parseInt(daysSelector.getSelectedItem().getValue().toString());
            } catch (NumberFormatException e) {
                return 30; // Default fallback
            }
        }
        return 30; // Default
    }

    private void fetchMiniStatement(String pin, int daysAgo) {
        try {
            // Encrypt PIN
            String encryptedPin = pinEncryptionService.encryptPin(pin);

            // Call Gateway API
            MiniStatementResponse response = gatewayGrpcClient.getMiniStatement(
                    atmSessionManager.getSessionToken(),
                    encryptedPin,
                    daysAgo);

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
        List<MiniStatementTransaction> transactions = response.getTransactionsList();

        if (transactions.isEmpty()) {
            AtmMessageBox.showInfo("No transactions found for the selected period.", "Info");
        } else {
            // Use ListModel for better data management
            ListModelList<MiniStatementTransaction> model = new ListModelList<>(transactions);
            transactionList.setModel(model);
        }

        if (accountNumberLabel != null && atmSessionManager.getAuthResponse() != null) {
            accountNumberLabel
                    .setValue("Account: " + atmSessionManager.getAuthResponse().getAccountNumber());
        }

        // Toggle Visibility
        if (pinInputSection != null)
            pinInputSection.setVisible(false);
        if (statementDisplaySection != null)
            statementDisplaySection.setVisible(true);
    }

    /**
     * Custom ListitemRenderer for MiniStatementTransaction
     * Following ZK best practices for separating data from presentation
     */
    private static class TransactionListitemRenderer implements ListitemRenderer<MiniStatementTransaction> {
        @Override
        public void render(Listitem item, MiniStatementTransaction txn, int index) throws Exception {
            // Date
            new Listcell(txn.getDate()).setParent(item);

            // Narration
            new Listcell(txn.getNarration()).setParent(item);

            // Reference Number
            new Listcell(txn.getReferenceNumber()).setParent(item);

            // Amount (Styled based on DR/CR)
            String amountStr = FormatUtil.formatAmount(Math.abs(txn.getAmount().getValue()));
            Listcell amountCell = new Listcell();

            if ("DR".equalsIgnoreCase(txn.getTransactionType())) {
                amountCell.setLabel("- " + amountStr);
                amountCell.setStyle("color: #FF5252; font-weight: bold;");
            } else {
                amountCell.setLabel("+ " + amountStr);
                amountCell.setStyle("color: #4CAF50; font-weight: bold;");
            }
            amountCell.setParent(item);

            // Balance
            String balanceStr = FormatUtil.formatAmount(txn.getBalance().getValue());
            new Listcell(balanceStr).setParent(item);
        }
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
