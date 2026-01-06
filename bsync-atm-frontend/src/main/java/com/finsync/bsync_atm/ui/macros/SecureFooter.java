package com.finsync.bsync_atm.ui.macros;

import com.finsync.bsync_atm.logic.service.GatewayGrpcClient;
import com.finsync.bsync_atm.logic.service.IAtmSessionManager;
import com.finsync.bankingsystem.gateway.grpc.atm.UnbindATMResponse;
import lombok.extern.slf4j.Slf4j;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.zkoss.zk.ui.Executions;
import org.zkoss.zk.ui.HtmlMacroComponent;
import org.zkoss.zk.ui.select.annotation.Listen;
import org.zkoss.zk.ui.select.annotation.Wire;
import org.zkoss.zk.ui.select.annotation.WireVariable;
import org.zkoss.zkplus.spring.SpringUtil;
import org.zkoss.zul.Button;
import org.zkoss.zul.Label;
import org.zkoss.zul.Messagebox;

/**
 * Macro component for the secure pages footer with logout and unbind.
 * Used across dashboard, cash-inventory, logs pages.
 */
@Slf4j
public class SecureFooter extends HtmlMacroComponent {

    private static final long serialVersionUID = 1L;

    @Wire
    private Button unbindBtn;

    @Wire
    private Button logoutBtn;

    @Wire
    private Label engineerNameLabel;

    public SecureFooter() {
        setMacroURI("/WEB-INF/macros/secure-footer.zul");
    }

    @Override
    public void afterCompose() {
        super.afterCompose();
        
        // Display authenticated user name
        Authentication auth = SecurityContextHolder.getContext().getAuthentication();
        String username = auth != null ? auth.getName() : "Engineer";
        if (engineerNameLabel != null) {
            engineerNameLabel.setValue(username);
        }
    }

    @Listen("onClick = #logoutBtn")
    public void onLogout() {
        try {
            log.info("Engineer logging out - clearing security context only");

            // Clear Spring Security context (engineer authentication)
            SecurityContextHolder.clearContext();

            // DO NOT invalidate session - ATM session must persist!
            // The ZK session represents the ATM machine, not the engineer login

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
            IAtmSessionManager atmSessionManager = (IAtmSessionManager) SpringUtil.getBean("atmSessionManager");
            GatewayGrpcClient gatewayGrpcClient = (GatewayGrpcClient) SpringUtil.getBean("gatewayGrpcClient");
            
            String atmId = atmSessionManager.getBoundAtmId();
            String machineId = atmSessionManager.getMachineId();

            log.info("Unbinding ATM '{}' from terminal '{}'", atmId, machineId);

            if (machineId == null) {
                log.warn("No persistent Machine ID found, attempting force unbind");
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
