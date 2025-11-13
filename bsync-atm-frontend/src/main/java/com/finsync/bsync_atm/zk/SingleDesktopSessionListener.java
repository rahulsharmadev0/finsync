package com.finsync.bsync_atm.zk;

import org.zkoss.zk.ui.Desktop;
import org.zkoss.zk.ui.Execution;
import org.zkoss.zk.ui.Session;
import org.zkoss.zk.ui.util.DesktopInit;
import org.zkoss.zk.ui.util.ExecutionInit;

/**
 * Enforces single desktop (tab/window) per session.
 * Combines both desktop initialization and execution monitoring in one class.
 */
public class SingleDesktopSessionListener implements DesktopInit, ExecutionInit {
    
    private static final String ATTR_ACTIVE_DESKTOP_ID = "ACTIVE_DESKTOP_ID";

    @Override
    public void init(Desktop desktop, Object request) {
        desktop.getSession().setAttribute(ATTR_ACTIVE_DESKTOP_ID, desktop.getId());
    }

    @Override
    public void init(Execution exec, Execution parent) throws Exception {
        Desktop desktop = exec.getDesktop();
        if (desktop != null) {
            Session session = desktop.getSession();
            if (session != null) {
                String activeDesktopId = (String) session.getAttribute(ATTR_ACTIVE_DESKTOP_ID);
                // Redirect if this desktop is not the active one
                if (activeDesktopId != null && !activeDesktopId.equals(desktop.getId())) {
                    exec.sendRedirect("/timeout.zul");
                }
            }
        }
    }
}