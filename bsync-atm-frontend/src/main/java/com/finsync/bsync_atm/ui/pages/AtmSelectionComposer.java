package com.finsync.bsync_atm.ui.pages;

import com.finsync.bsync_atm.logic.service.IAtmSessionManager;
import com.finsync.bsync_atm.logic.service.GatewayGrpcClient;
import com.finsync.bsync_atm.logic.service.IAtmBindingHeartbeatService;
import com.finsync.bsync_atm.logic.config.AtmConfig;
import com.finsync.bsync_atm.logic.config.HsmConfig;
import com.finsync.bsync_atm.logic.service.HsmService;
import com.finsync.bankingsystem.gateway.grpc.atm.*;
import lombok.extern.slf4j.Slf4j;

import org.zkoss.zk.ui.Executions;
import org.zkoss.zk.ui.event.Event;
import org.zkoss.zk.ui.select.SelectorComposer;
import org.zkoss.zk.ui.select.annotation.Listen;
import org.zkoss.zk.ui.select.annotation.VariableResolver;
import org.zkoss.zk.ui.select.annotation.Wire;
import org.zkoss.zk.ui.select.annotation.WireVariable;
import org.zkoss.zkplus.spring.DelegatingVariableResolver;
import org.zkoss.zul.*;
import org.springframework.web.context.WebApplicationContext;
import org.springframework.web.context.support.WebApplicationContextUtils;
import javax.servlet.ServletContext;

import java.util.List;
import java.util.stream.Collectors;

/**
 * Controller for ATM Selection page.
 * Allows engineer to selecting an ATM to bind this terminal to.
 */
@Slf4j
@VariableResolver(DelegatingVariableResolver.class)
public class AtmSelectionComposer extends SelectorComposer<Window> {
    private static final long serialVersionUID = 1L;

    @Wire
    private Textbox ifscFilter;

    @Wire
    private Combobox atmTypeFilter;

    @Wire
    private Listbox atmListbox;

    @Wire
    private Button confirmBtn;

    // Spring beans - check all for null status
    @WireVariable
    private GatewayGrpcClient gatewayGrpcClient;

    @WireVariable
    private IAtmSessionManager atmSessionManager;

    @WireVariable
    private AtmConfig atmConfig;

    @WireVariable
    private HsmConfig hsmConfig;

    @WireVariable
    private HsmService hsmService;

    @WireVariable
    private IAtmBindingHeartbeatService atmBindingHeartbeatService;

    private List<ATMInfo> allAtms;

    @Override
    public void doAfterCompose(Window comp) throws Exception {
        super.doAfterCompose(comp);

        log.info("ATM Selection Page loaded");

        // ===== DIAGNOSTIC: Log all bean states =====
        logBeanDiagnostics(comp);

        // Guard: redirect if already bound
        if (atmSessionManager != null && atmSessionManager.isAtmBound()) {
            log.info("ATM already bound, redirecting to dashboard");
            Executions.sendRedirect("/secure/dashboard.zul");
            return;
        }

        loadAtms();
    }

    /**
     * DIAGNOSTIC: Log the state of all beans to help debug injection issues
     */
    private void logBeanDiagnostics(Window comp) {
        log.info("========== BEAN DIAGNOSTICS START ==========");

        // Check @WireVariable injected beans
        log.info("[WIREVARIABLE BEANS]");
        log.info("  gatewayGrpcClient: {}", gatewayGrpcClient != null ? "INJECTED ✓" : "NULL ✗");
        log.info("  atmSessionManager: {}", atmSessionManager != null ? "INJECTED ✓" : "NULL ✗");
        log.info("  atmConfig: {}", atmConfig != null ? "INJECTED ✓" : "NULL ✗");
        log.info("  hsmConfig: {}", hsmConfig != null ? "INJECTED ✓" : "NULL ✗");
        log.info("  hsmService: {}", hsmService != null ? "INJECTED ✓" : "NULL ✗");

        // Check static AtmConfig.INSTANCE
        log.info("[STATIC SINGLETONS]");
        log.info("  AtmConfig.INSTANCE: {}", AtmConfig.INSTANCE != null ? "EXISTS ✓" : "NULL ✗");
        if (AtmConfig.INSTANCE != null) {
            log.info("    grpcHost: {}", AtmConfig.INSTANCE.getGrpcHost());
            log.info("    grpcPort: {}", AtmConfig.INSTANCE.getGrpcPort());
        }

        // Check Spring ApplicationContext directly
        log.info("[SPRING CONTEXT]");
        try {
            // Correct way to get ServletContext in ZK
            ServletContext servletContext = (ServletContext) comp.getDesktop().getWebApp().getServletContext();
            WebApplicationContext springContext = WebApplicationContextUtils.getWebApplicationContext(servletContext);

            if (springContext != null) {
                log.info("  Spring WebApplicationContext: EXISTS ✓");
                log.info("  Bean count: {}", springContext.getBeanDefinitionCount());

                // List all registered beans
                String[] beanNames = springContext.getBeanDefinitionNames();
                log.info("  Registered beans ({} total):", beanNames.length);
                for (String beanName : beanNames) {
                    try {
                        Object bean = springContext.getBean(beanName);
                        log.info("    - {}: {} ({})", beanName,
                                bean != null ? "INSTANTIATED ✓" : "NULL ✗",
                                bean != null ? bean.getClass().getSimpleName() : "N/A");
                    } catch (Exception e) {
                        log.info("    - {}: FAILED ✗ ({})", beanName, e.getMessage());
                    }
                }

                // Try to get specific beans by type
                log.info("[SPRING CONTEXT - GET BY TYPE]");
                tryGetBean(springContext, "GatewayGrpcClient", GatewayGrpcClient.class);
                tryGetBean(springContext, "AtmSessionManager", IAtmSessionManager.class);
                tryGetBean(springContext, "AtmConfig", AtmConfig.class);
                tryGetBean(springContext, "HsmConfig", HsmConfig.class);
                tryGetBean(springContext, "HsmService", HsmService.class);

            } else {
                log.warn("  Spring WebApplicationContext: NULL ✗");
            }
        } catch (Exception e) {
            log.error("  Error accessing Spring context: {}", e.getMessage());
        }

        log.info("========== BEAN DIAGNOSTICS END ==========");
    }

    private void tryGetBean(WebApplicationContext ctx, String name, Class<?> type) {
        try {
            Object bean = ctx.getBean(type);
            log.info("    {} by type: {} ({})", name,
                    bean != null ? "FOUND ✓" : "NULL ✗",
                    bean != null ? bean.getClass().getName() : "N/A");
        } catch (Exception e) {
            log.info("    {} by type: NOT FOUND ✗ ({})", name, e.getMessage());
        }
    }

    private void loadAtms() {
        try {
            // Fetch all ATMs (no filter initially)
            ListATMsRequest request = ListATMsRequest.newBuilder().build();
            ListATMsResponse response = gatewayGrpcClient.listAvailableATMs(request);
            allAtms = response.getAtmsList();

            renderAtms(allAtms);

        } catch (Exception e) {
            log.error("Failed to load ATMs", e);
            Messagebox.show("Failed to load ATMs: " + e.getMessage(), "Error", Messagebox.OK, Messagebox.ERROR);
        }
    }

    private void renderAtms(List<ATMInfo> atms) {
        atmListbox.getItems().clear();

        if (atms == null || atms.isEmpty()) {
            atmListbox.appendChild(new Listitem("No ATMs found"));
            return;
        }

        for (ATMInfo atm : atms) {
            Listitem item = new Listitem();
            item.setValue(atm);

            item.appendChild(new Listcell(atm.getAtmId()));

            // Format location
            String location = String.format("%s, %s", atm.getLocationCity(), atm.getLocationState());
            item.appendChild(new Listcell(location));

            item.appendChild(new Listcell(atm.getType().name()));

            // Status with style
            Listcell statusCell = new Listcell(atm.getStatus().name());
            if (atm.getStatus() == ATMStatus.ONLINE) {
                statusCell.setStyle("color: green; font-weight: bold;");
            } else if (atm.getStatus() == ATMStatus.OFFLINE) {
                statusCell.setStyle("color: red;");
            }
            item.appendChild(statusCell);

            atmListbox.appendChild(item);
        }

        // Disable bind button initially
        confirmBtn.setDisabled(true);
    }

    @Listen("onSelect = #atmListbox")
    public void onSelectAtm() {
        if (atmListbox.getSelectedItem() != null) {
            confirmBtn.setDisabled(false);
        }
    }

    @Listen("onMachineIdReceived = #atmSelectionWin")
    public void onMachineIdReceived(Event event) {
        String machineId = (String) event.getData();
        log.info("Received persistent Machine ID from browser: {}", machineId);

        // Store in session context
        atmSessionManager.setMachineId(machineId);

        // Enable binding UI or Auto-Refresh
        Messagebox.show("Terminal Identity Established: " + machineId,
                "System Info", Messagebox.OK, Messagebox.INFORMATION);
    }

    @Listen("onClick = #confirmBtn")
    public void onBind() {
        Listitem selected = atmListbox.getSelectedItem();
        if (selected == null) {
            Messagebox.show("Please select an ATM first", "Warning", Messagebox.OK, Messagebox.EXCLAMATION);
            return;
        }

        ATMInfo atm = selected.getValue();
        if (atm == null)
            return;

        log.info("Attempting distributed binding to ATM: {}", atm.getAtmId());

        try {
            // Get machine ID from Session Manager (populated by Client-Side JS)
            String machineId = atmSessionManager.getMachineId();
            if (machineId == null || machineId.isBlank()) {
                Messagebox.show("Machine ID not yet received from terminal. Please wait a moment or refresh.",
                        "Initialization Error", Messagebox.OK, Messagebox.ERROR);
                return;
            }

            // Step 1: Request distributed binding from gateway (server-side lock)
            BindATMResponse bindResponse = gatewayGrpcClient.bindATM(atm.getAtmId(), machineId);

            log.info("Bind response: status={}, message={}", bindResponse.getStatus(), bindResponse.getMessage());

            // Handle binding response
            switch (bindResponse.getStatus()) {
                case BOUND_SUCCESSFULLY:
                case ALREADY_BOUND_SAME_MACHINE:
                    // Success - proceed with local binding
                    performLocalBinding(atm, bindResponse);
                    break;

                case ATM_BOUND_TO_ANOTHER:
                    Messagebox.show("ATM " + atm.getAtmId() + " is already bound to another terminal.\n\n" +
                            "Please select a different ATM or wait for the binding to expire.",
                            "ATM Unavailable", Messagebox.OK, Messagebox.EXCLAMATION);
                    // Refresh ATM list to show updated availability
                    loadAtms();
                    break;

                case MACHINE_BOUND_TO_ANOTHER:
                    Messagebox.show("This terminal is already bound to a different ATM.\n\n" +
                            "Please unbind from the current ATM before binding to a new one.",
                            "Terminal Already Bound", Messagebox.OK, Messagebox.EXCLAMATION);
                    break;

                case ATM_NOT_FOUND:
                    Messagebox.show("ATM " + atm.getAtmId() + " was not found.\n\n" +
                            "The ATM list will be refreshed.",
                            "ATM Not Found", Messagebox.OK, Messagebox.ERROR);
                    loadAtms();
                    break;

                case ATM_OFFLINE:
                    Messagebox.show("ATM " + atm.getAtmId() + " is currently offline.\n\n" +
                            "Please select an online ATM.",
                            "ATM Offline", Messagebox.OK, Messagebox.EXCLAMATION);
                    loadAtms();
                    break;

                default:
                    Messagebox.show("Unexpected binding status: " + bindResponse.getStatus() + "\n\n" +
                            bindResponse.getMessage(),
                            "Binding Error", Messagebox.OK, Messagebox.ERROR);
                    break;
            }

        } catch (Exception e) {
            log.error("Failed to bind ATM via distributed lock", e);
            Messagebox.show("Failed to bind ATM: " + e.getMessage() + "\n\n" +
                    "Please check network connectivity and try again.",
                    "Binding Error", Messagebox.OK, Messagebox.ERROR);
        }
    }

    /**
     * Perform local binding after successful distributed binding.
     * This stores the ATM info in the local session for quick access.
     */
    private void performLocalBinding(ATMInfo atm, BindATMResponse bindResponse) {
        try {
            // Bind ATM in local session
            atmSessionManager.bindATM(
                    atm.getAtmId(),
                    atm.getIfscCode(),
                    atm.getLocationCity() + ", " + atm.getLocationState(),
                    atm.getType().name());

            // Start heartbeat service to maintain binding
            if (atmBindingHeartbeatService != null) {
                atmBindingHeartbeatService.startHeartbeat();
                log.info("Started heartbeat service for ATM binding");
            }

            String successMessage = bindResponse.getStatus() == BindingStatus.ALREADY_BOUND_SAME_MACHINE
                    ? "ATM " + atm.getAtmId() + " reconnected successfully!"
                    : "ATM " + atm.getAtmId() + " bound successfully!";

            Messagebox.show(successMessage,
                    "Success", Messagebox.OK, Messagebox.INFORMATION,
                    e -> Executions.sendRedirect("/secure/dashboard.zul"));

        } catch (Exception e) {
            log.error("Failed to complete local binding after distributed lock", e);
            // Try to release the distributed lock since local binding failed
            try {
                String machineId = atmSessionManager.getMachineId();
                if (machineId != null) {
                    gatewayGrpcClient.unbindATM(atm.getAtmId(), machineId);
                    log.info("Released distributed lock after local binding failure");
                }
            } catch (Exception unbindEx) {
                log.error("Failed to release distributed lock", unbindEx);
            }
            Messagebox.show("Failed to complete ATM binding: " + e.getMessage(),
                    "Error", Messagebox.OK, Messagebox.ERROR);
        }
    }

    /**
     * Apply filters to ATM list in real-time.
     * Called whenever filter inputs change.
     */
    @Listen("onChanging = #ifscFilter; onSelect = #atmTypeFilter")
    public void onFilterChange(Event event) {
        applyFilters();
    }

    /**
     * Clear all filters and display all ATMs.
     */
    @Listen("onClick = #clearFilterBtn")
    public void onClearFilter() {
        ifscFilter.setValue("");
        atmTypeFilter.setSelectedIndex(0);
        applyFilters();
    }

    /**
     * Helper method to apply current filter values to the ATM list.
     */
    private void applyFilters() {
        if (allAtms == null) {
            return;
        }

        // Get filter values
        String ifscValue = ifscFilter.getValue();
        String atmTypeValue = atmTypeFilter.getSelectedItem() != null
                ? atmTypeFilter.getSelectedItem().getValue()
                : "";

        // Apply filters
        List<ATMInfo> filtered = allAtms.stream()
                .filter(atm -> {
                    // IFSC filter (partial match, case-insensitive)
                    if (ifscValue != null && !ifscValue.trim().isEmpty()) {
                        if (atm.getIfscCode() == null ||
                                !atm.getIfscCode().toUpperCase().contains(ifscValue.toUpperCase().trim())) {
                            return false;
                        }
                    }

                    // ATM Type filter (exact match)
                    if (atmTypeValue != null && !atmTypeValue.trim().isEmpty()) {
                        if (!atm.getType().name().equals(atmTypeValue)) {
                            return false;
                        }
                    }

                    return true;
                })
                .collect(Collectors.toList());

        renderAtms(filtered);
    }
}
