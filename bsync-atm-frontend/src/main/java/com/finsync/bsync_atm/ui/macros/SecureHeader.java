package com.finsync.bsync_atm.ui.macros;

import org.zkoss.zk.ui.Executions;
import org.zkoss.zk.ui.HtmlMacroComponent;
import org.zkoss.zk.ui.event.Events;
import org.zkoss.zk.ui.event.ForwardEvent;
import org.zkoss.zul.Button;

import java.util.Map;
import java.util.LinkedHashMap;

/**
 * Macro component for the secure pages header with navigation.
 * Used across dashboard, cash-inventory, logs pages.
 * Detects active page from current URL automatically.
 */
public class SecureHeader extends HtmlMacroComponent {

    private static final long serialVersionUID = 1L;
    
    private static final String CSS_ACTIVE = "navbtn-active";
    private static final String CSS_DEFAULT = "navbtn";

    private final Map<String, NavItem> navItems = new LinkedHashMap<>();
    private String activePage = "";

    public SecureHeader() {
        setMacroURI("/WEB-INF/macros/secure-header.zul");
    }

    @Override
    public void afterCompose() {
        super.afterCompose();
        
        // Register navigation items: pageKey -> (buttonId, redirectPath)
        registerNavItem("dashboard", "navDashboardBtn", "/secure/dashboard.zul");
        registerNavItem("cash-inventory", "navCashInventoryBtn", "/secure/cash-inventory.zul");
        registerNavItem("logs", "navLogsBtn", "/secure/logs.zul");
        
        detectActivePage();
        updateActiveState();
    }

    private void registerNavItem(String pageKey, String buttonId, String redirectPath) {
        Button btn = (Button) getFellowIfAny(buttonId);
        if (btn != null) {
            btn.addForward(Events.ON_CLICK, this, "onNavigate");
            btn.setAttribute("pageKey", pageKey);
            navItems.put(pageKey, new NavItem(btn, redirectPath));
        }
    }

    private void detectActivePage() {
        String requestPath = Executions.getCurrent().getDesktop().getRequestPath();
        if (requestPath != null) {
            for (String pageKey : navItems.keySet()) {
                if (requestPath.contains(pageKey)) {
                    activePage = pageKey;
                    return;
                }
            }
        }
    }

    private void updateActiveState() {
        navItems.forEach((pageKey, item) -> 
            item.button.setSclass(pageKey.equals(activePage) ? CSS_ACTIVE : CSS_DEFAULT)
        );
    }

    public void onNavigate(ForwardEvent event) {
        Button btn = (Button) event.getOrigin().getTarget();
        String pageKey = (String) btn.getAttribute("pageKey");
        
        if (pageKey != null && !pageKey.equals(activePage)) {
            NavItem item = navItems.get(pageKey);
            if (item != null) {
                Executions.sendRedirect(item.redirectPath);
            }
        }
    }

    public void setActivePage(String page) {
        this.activePage = page;
        updateActiveState();
    }

    public String getActivePage() {
        return activePage;
    }

    private static class NavItem {
        final Button button;
        final String redirectPath;

        NavItem(Button button, String redirectPath) {
            this.button = button;
            this.redirectPath = redirectPath;
        }
    }
}
