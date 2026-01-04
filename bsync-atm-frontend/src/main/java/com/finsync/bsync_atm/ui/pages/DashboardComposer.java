package com.finsync.bsync_atm.ui.pages;

import com.finsync.bsync_atm.logic.service.IAtmSessionManager;
import com.finsync.bsync_atm.logic.service.GatewayGrpcClient;
import com.finsync.bsync_atm.logic.service.CashStatusService;
import com.finsync.bsync_atm.logic.service.CashStatusService.CashStatusSummary;
import com.finsync.bsync_atm.logic.service.CashStatusService.CashBreakdown;
import com.finsync.bsync_atm.logic.service.CashStatusService.DenominationRow;
import com.finsync.bsync_atm.logic.config.AtmConfig;
import com.finsync.bankingsystem.gateway.grpc.atm.*;
import lombok.extern.slf4j.Slf4j;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;

import org.zkoss.zk.ui.Component;
import org.zkoss.zk.ui.Executions;
import org.zkoss.zk.ui.select.SelectorComposer;
import org.zkoss.zk.ui.select.annotation.Listen;
import org.zkoss.zk.ui.select.annotation.VariableResolver;
import org.zkoss.zk.ui.select.annotation.Wire;
import org.zkoss.zk.ui.select.annotation.WireVariable;
import org.zkoss.zkplus.spring.DelegatingVariableResolver;
import org.zkoss.zul.*;

/**
 * Dashboard composer for engineer dashboard.
 * Shows bound ATM information, cash status, and capabilities.
 */
@Slf4j
@VariableResolver(DelegatingVariableResolver.class)
public class DashboardComposer extends SelectorComposer<Window> {
    private static final long serialVersionUID = 1L;

    // ========== ATM Info Labels ==========
    @Wire
    private Label atmIdLabel;

    @Wire
    private Label locationLabel;

    @Wire
    private Label statusLabel;

    @Wire
    private Label typeLabel;

    @Wire
    private Label ifscLabel;

    @Wire
    private Label bankNameLabel;

    @Wire
    private Label lastMaintenanceDateLabel;

    @Wire
    private Label lastMaintenanceTimeLabel;

    @Wire
    private Label nextScheduleDateLabel;

    @Wire
    private Label nextScheduleTimeLabel;

    @Wire
    private Label engineerNameLabel;

    // ========== Cash Status Components ==========
    @Wire
    private Div cashSummaryView;

    @Wire
    private Div cashBreakdownView;

    @Wire
    private Button flipCashBtn;

    @Wire
    private Label currentBalanceLabel;

    @Wire
    private Label totalCapacityLabel;

    @Wire
    private Label fillPercentageLabel;

    @Wire
    private Div progressFill;

    @Wire
    private Rows denominationRows;

    @Wire
    private Label breakdownTotalLabel;

    // ========== ATM Capabilities ==========
    @Wire
    private Checkbox capWithdrawal;

    @Wire
    private Checkbox capDeposit;

    @Wire
    private Checkbox capBalance;

    @Wire
    private Checkbox capMiniStatement;

    @Wire
    private Checkbox capPinChange;

    @Wire
    private Label capPinChangeLabel;

    @Wire
    private Checkbox capFundTransfer;

    @Wire
    private Label capFundTransferLabel;

    // ========== Spring Beans ==========
    @WireVariable
    private GatewayGrpcClient gatewayGrpcClient;

    @WireVariable
    private IAtmSessionManager atmSessionManager;

    @WireVariable
    private AtmConfig atmConfig;

    @WireVariable
    private CashStatusService cashStatusService;

    // State
    private boolean showingBreakdown = false;

    @Override
    public void doAfterCompose(Window comp) throws Exception {
        super.doAfterCompose(comp);

        // Guard: redirect if not bound
        if (atmSessionManager == null || !atmSessionManager.isAtmBound()) {
            log.warn("ATM not bound, redirecting to selection page");
            Executions.sendRedirect("/secure/atm-selection.zul");
            return;
        }

        // Load all data
        loadATMData();
        loadCashStatus();
        setupCapabilityListeners();
    }

    private void loadATMData() {
        try {
            String atmId = atmSessionManager.getBoundAtmId();
            log.info("Loading dashboard for ATM: {}", atmId);

            // Get ATM status from server
            ATMStatusResponse response = gatewayGrpcClient.getATMStatus(atmId);
            ATMInfo atmInfo = response.getAtmInfo();

            // Populate UI with ATM data
            atmIdLabel.setValue(atmInfo.getAtmId());

            // Construct location string from address fields
            String location = String.format("%s, %s, %s",
                    atmInfo.getLocationAddressLine1(),
                    atmInfo.getLocationCity(),
                    atmInfo.getLocationState());
            locationLabel.setValue(location);

            typeLabel.setValue(atmInfo.getType().name());
            ifscLabel.setValue(atmInfo.getIfscCode() != null ? atmInfo.getIfscCode() : "N/A");

            // Set bank name from config
            bankNameLabel.setValue(atmConfig.getBankFullName());

            // Status with color coding
            ATMStatus status = atmInfo.getStatus();
            String statusText = switch (status) {
                case ONLINE -> "Online ✓";
                case OFFLINE -> "Offline ✗";
                case MAINTENANCE -> "Maintenance";
                default -> "Unknown";
            };
            statusLabel.setValue(statusText);

            // Display authenticated user name
            Authentication auth = SecurityContextHolder.getContext().getAuthentication();
            String username = auth != null ? auth.getName() : "Engineer";
            engineerNameLabel.setValue(username);

            log.info("Dashboard loaded successfully for ATM: {}", atmId);

        } catch (Exception e) {
            log.error("Failed to load ATM data", e);
            Messagebox.show("Failed to load ATM dashboard: " + e.getMessage(),
                    "Error", Messagebox.OK, Messagebox.ERROR);
        }
    }

    /**
     * Load cash status from local database via CashStatusService
     */
    private void loadCashStatus() {
        try {
            String atmId = atmSessionManager.getBoundAtmId();
            
            if (cashStatusService == null) {
                log.warn("CashStatusService not injected, cash status unavailable");
                currentBalanceLabel.setValue("N/A");
                totalCapacityLabel.setValue("N/A");
                fillPercentageLabel.setValue("N/A");
                return;
            }

            // Load summary
            CashStatusSummary summary = cashStatusService.getCashStatusSummary(atmId);
            currentBalanceLabel.setValue(summary.getFormattedBalance());
            totalCapacityLabel.setValue(summary.getFormattedCapacity());
            fillPercentageLabel.setValue(summary.getFormattedPercentage());
            
            // Update progress bar width
            double percentage = summary.getFillPercentage();
            progressFill.setStyle("width: " + percentage + "%;");
            
            // Set color based on level
            if (percentage < 25) {
                progressFill.setSclass("progress-fill progress-low");
            } else if (percentage < 50) {
                progressFill.setSclass("progress-fill progress-medium");
            } else {
                progressFill.setSclass("progress-fill progress-good");
            }

            // Load breakdown
            CashBreakdown breakdown = cashStatusService.getCashBreakdown(atmId);
            populateBreakdownGrid(breakdown);
            breakdownTotalLabel.setValue(breakdown.getFormattedTotal());

            log.info("Cash status loaded: balance={}, capacity={}, fill={}%",
                    summary.getFormattedBalance(), summary.getFormattedCapacity(), 
                    String.format("%.1f", percentage));

        } catch (Exception e) {
            log.error("Failed to load cash status", e);
            currentBalanceLabel.setValue("Error");
            totalCapacityLabel.setValue("Error");
            fillPercentageLabel.setValue("Error");
        }
    }

    /**
     * Populate the denomination breakdown grid
     */
    private void populateBreakdownGrid(CashBreakdown breakdown) {
        denominationRows.getChildren().clear();

        for (DenominationRow rowData : breakdown.getDenominationRows()) {
            Row row = new Row();
            
            Label denomLabel = new Label(rowData.getDenominationLabel());
            if (rowData.isLow()) {
                denomLabel.setSclass("denomination-low");
            }
            row.appendChild(denomLabel);
            
            Label countLabel = new Label(rowData.getCountDisplay());
            if (rowData.isLow()) {
                countLabel.setSclass("denomination-low");
            }
            row.appendChild(countLabel);
            
            Label amountLabel = new Label(rowData.getFormattedAmount());
            row.appendChild(amountLabel);

            denominationRows.appendChild(row);
        }
    }

    /**
     * Setup listeners for capability toggles.
     * These update the ATM session manager AND sync to the Gateway.
     */
    private void setupCapabilityListeners() {
        // Initialize capabilities from server metadata first
        atmSessionManager.initializeCapabilities();
        
        // Set initial checkbox states from session
        capWithdrawal.setChecked(atmSessionManager.isWithdrawalEnabled());
        capDeposit.setChecked(atmSessionManager.isDepositEnabled());
        capBalance.setChecked(atmSessionManager.isBalanceInquiryEnabled());
        capMiniStatement.setChecked(atmSessionManager.isMiniStatementEnabled());
        capPinChange.setChecked(atmSessionManager.isPinChangeEnabled());
        capFundTransfer.setChecked(atmSessionManager.isFundTransferEnabled());
        
        // Withdrawal capability
        capWithdrawal.addEventListener("onCheck", e -> {
            boolean checked = capWithdrawal.isChecked();
            atmSessionManager.setWithdrawalEnabled(checked);
            syncCapabilitiesToGateway();
        });
        
        // Deposit capability
        capDeposit.addEventListener("onCheck", e -> {
            boolean checked = capDeposit.isChecked();
            atmSessionManager.setDepositEnabled(checked);
            syncCapabilitiesToGateway();
        });
        
        // Balance Inquiry capability
        capBalance.addEventListener("onCheck", e -> {
            boolean checked = capBalance.isChecked();
            atmSessionManager.setBalanceInquiryEnabled(checked);
            syncCapabilitiesToGateway();
        });
        
        // Mini Statement capability
        capMiniStatement.addEventListener("onCheck", e -> {
            boolean checked = capMiniStatement.isChecked();
            atmSessionManager.setMiniStatementEnabled(checked);
            syncCapabilitiesToGateway();
        });
        
        // PIN Change capability
        capPinChange.addEventListener("onCheck", e -> {
            boolean checked = capPinChange.isChecked();
            atmSessionManager.setPinChangeEnabled(checked);
            capPinChangeLabel.setSclass(checked ? "capability-label" : "capability-label disabled");
            syncCapabilitiesToGateway();
        });

        // Fund Transfer capability - Note: Not synced to gateway (not in proto)
        capFundTransfer.addEventListener("onCheck", e -> {
            boolean checked = capFundTransfer.isChecked();
            atmSessionManager.setFundTransferEnabled(checked);
            capFundTransferLabel.setSclass(checked ? "capability-label" : "capability-label disabled");
            // Fund transfer is local-only (not in gateway schema)
            log.info("Fund transfer capability changed to: {} (local only)", checked);
        });

        // Initial state for disabled capabilities labels
        if (!capPinChange.isChecked()) {
            capPinChangeLabel.setSclass("capability-label disabled");
        }
        if (!capFundTransfer.isChecked()) {
            capFundTransferLabel.setSclass("capability-label disabled");
        }
    }

    /**
     * Sync current capability settings to the Gateway server.
     * This persists the changes in the central database.
     */
    private void syncCapabilitiesToGateway() {
        try {
            String atmId = atmSessionManager.getBoundAtmId();
            String machineId = atmSessionManager.getMachineId();
            
            UpdateCapabilitiesResponse response = gatewayGrpcClient.updateATMCapabilities(
                    atmId,
                    machineId,
                    atmSessionManager.isWithdrawalEnabled(),
                    atmSessionManager.isDepositEnabled(),
                    atmSessionManager.isBalanceInquiryEnabled(),
                    atmSessionManager.isMiniStatementEnabled(),
                    atmSessionManager.isPinChangeEnabled()
            );
            
            if (response.getSuccess()) {
                log.info("ATM capabilities synced to gateway successfully");
            } else {
                log.warn("Failed to sync ATM capabilities to gateway: {}", response.getMessage());
                Messagebox.show("Failed to save capability changes: " + response.getMessage(),
                        "Warning", Messagebox.OK, Messagebox.EXCLAMATION);
            }
        } catch (Exception e) {
            log.error("Error syncing capabilities to gateway", e);
            Messagebox.show("Failed to save capability changes to server. Changes are local only.",
                    "Warning", Messagebox.OK, Messagebox.EXCLAMATION);
        }
    }

    /**
     * Toggle between cash summary and breakdown views
     */
    @Listen("onClick = #flipCashBtn")
    public void onFlipCashView() {
        showingBreakdown = !showingBreakdown;

        cashSummaryView.setVisible(!showingBreakdown);
        cashBreakdownView.setVisible(showingBreakdown);
        flipCashBtn.setLabel(showingBreakdown ? "SUMMARY" : "BREAKDOWN");
    }

    /**
     * Navigate to Cash Inventory Manager
     */
    @Listen("onClick = #cashInventoryBtn")
    public void onCashInventory() {
        Executions.sendRedirect("/secure/cash-inventory.zul");
    }

    /**
     * Refresh cash status data
     */
    @Listen("onClick = #refreshCashBtn")
    public void onRefreshCash() {
        loadCashStatus();
    }

    @Listen("onClick = #logoutBtn")
    public void onLogout() {
        try {
            log.info("Engineer logging out - clearing security context only");

            // Clear Spring Security context (engineer authentication)
            SecurityContextHolder.clearContext();

            // DO NOT invalidate session - ATM session must persist!
            // The ZK session represents the ATM machine, not the engineer login
            // 1 ZK Session = 1 ATM Machine

            // Redirect to home (will go to customer flow since ATM is still bound)
            Executions.sendRedirect("/");

        } catch (Exception e) {
            log.error("Error during logout", e);
            Messagebox.show("Error during logout: " + e.getMessage(),
                    "Error", Messagebox.OK, Messagebox.ERROR);
        }
    }

    @Listen("onClick = #unbindBtn")
    public void onUnbind() {
        Messagebox.show("Are you sure you want to unbind this terminal from the ATM?\n\n" +
                "This will release the lock and allow other terminals to bind to this ATM.",
                "Confirm Unbind", Messagebox.YES | Messagebox.NO, Messagebox.QUESTION,
                event -> {
                    if ("onYes".equals(event.getName())) {
                        performUnbind();
                    }
                });
    }

    private void performUnbind() {
        try {
            String atmId = atmSessionManager.getBoundAtmId();
            String machineId = atmSessionManager.getMachineId();

            log.info("Unbinding ATM '{}' from terminal '{}'", atmId, machineId);

            if (machineId == null) {
                // Fallback for sessions initiated before persistence fix
                log.warn(
                        "No persistent Machine ID found, attempting force unbind without lock release on server (stale cleanup will handle it)");
            } else {
                // Attempt server-side unbind
                UnbindATMResponse response = gatewayGrpcClient.unbindATM(atmId, machineId);
                log.info("Unbind response: success={}", response.getSuccess());

                if (!response.getSuccess()) {
                    log.warn("Server reported unbind failure, proceeding with local clear anyway");
                }
            }

            // Clear local session binding
            atmSessionManager.clearAtmBinding();

            Messagebox.show("ATM unbound successfully.", "Success", Messagebox.OK, Messagebox.INFORMATION,
                    e -> Executions.sendRedirect("/secure/atm-selection.zul"));

        } catch (Exception e) {
            log.error("Failed to unbind ATM", e);
            Messagebox.show("Failed to unbind ATM: " + e.getMessage(),
                    "Error", Messagebox.OK, Messagebox.ERROR);
        }
    }
}
