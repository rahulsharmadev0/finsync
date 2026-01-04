package com.finsync.bsync_atm.ui.pages;

import com.finsync.bsync_atm.logic.service.IAtmSessionManager;
import com.finsync.bsync_atm.logic.service.GatewayGrpcClient;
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
import org.zkoss.zul.Label;
import org.zkoss.zul.Messagebox;
import org.zkoss.zul.Window;

/**
 * Dashboard composer for engineer dashboard.
 * Shows bound ATM information and status.
 */
@Slf4j
@VariableResolver(DelegatingVariableResolver.class)
public class DashboardComposer extends SelectorComposer<Window> {
    private static final long serialVersionUID = 1L;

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

    // Spring beans injected via ZK Variable Resolver
    @WireVariable
    private GatewayGrpcClient gatewayGrpcClient;

    @WireVariable
    private IAtmSessionManager atmSessionManager;

    @WireVariable
    private AtmConfig atmConfig;

    @Override
    public void doAfterCompose(Window comp) throws Exception {
        super.doAfterCompose(comp);

        // Guard: redirect if not bound
        if (atmSessionManager == null || !atmSessionManager.isAtmBound()) {
            log.warn("ATM not bound, redirecting to selection page");
            Executions.sendRedirect("/secure/atm-selection.zul");
            return;
        }

        // Load ATM data
        loadATMData();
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

    private String formatAtmInfo(ATMInfo atm) {
        String location = String.format("%s, %s", atm.getLocationCity(), atm.getLocationState());
        return String.format("%s - %s", atm.getAtmId(), location);
    }

    private String getStatusLabel(ATMStatus status) {
        return switch (status) {
            case ONLINE -> "Online";
            case OFFLINE -> "Offline";
            case MAINTENANCE -> "Maintenance";
            default -> "Unknown";
        };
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
}
