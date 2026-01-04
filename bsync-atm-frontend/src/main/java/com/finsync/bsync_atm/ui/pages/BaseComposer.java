package com.finsync.bsync_atm.ui.pages;

import org.springframework.beans.factory.annotation.Autowired;
import org.zkoss.zk.ui.Component;
import org.zkoss.zk.ui.Executions;
import org.zkoss.zk.ui.select.SelectorComposer;

import org.zkoss.zk.ui.select.annotation.VariableResolver;
import org.zkoss.zk.ui.select.annotation.WireVariable;
import org.zkoss.zkplus.spring.DelegatingVariableResolver;

import com.finsync.bsync_atm.logic.service.IAtmSessionManager;
import com.finsync.bsync_atm.logic.service.GatewayGrpcClient;

/**
 * Base composer for ATM pages. Handles common logic like authentication checks
 * and Numpad integration.
 */
@VariableResolver(DelegatingVariableResolver.class)
public abstract class BaseComposer<T extends Component> extends SelectorComposer<T> {

    private static final long serialVersionUID = 1L;

    @WireVariable
    protected IAtmSessionManager atmSessionManager;

    @WireVariable
    protected GatewayGrpcClient gatewayGrpcClient;

    @Override
    public void doAfterCompose(T comp) throws Exception {
        super.doAfterCompose(comp);

        if (requiresAuthentication() && !checkAuthentication()) {
            return;
        }

        doAfterComposeAuthenticated(comp);
    }

    /**
     * Logic to execute after composition and successful authentication (if
     * required).
     */
    protected abstract void doAfterComposeAuthenticated(T comp) throws Exception;

    /**
     * Whether this page requires the user to be authenticated. Defaults to true.
     */
    protected boolean requiresAuthentication() {
        return false;
    }

    /**
     * Checks if the user is authenticated. If not, redirects to the login page.
     * 
     * @return true if authenticated, false otherwise.
     */
    protected boolean checkAuthentication() {
        if (!atmSessionManager.isAuthenticated()) {
            Executions.sendRedirect("virtual-card-login.zul");
            return false;
        }
        return true;
    }

    protected void navigateTo(String page) {
        Executions.sendRedirect(page);
    }

    protected void navigateToMainMenu() {
        navigateTo("main-menu.zul");
    }
}
