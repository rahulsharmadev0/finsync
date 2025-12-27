package com.finsync.bsync_atm.ui.macros;

import org.zkoss.zk.ui.Component;
import org.zkoss.zk.ui.Executions;
import org.zkoss.zk.ui.HtmlMacroComponent;
import org.zkoss.zk.ui.event.Event;
import org.zkoss.zk.ui.event.EventListener;
import org.zkoss.zk.ui.event.Events;
import org.zkoss.zk.ui.select.annotation.Listen;
import org.zkoss.zk.ui.select.annotation.Wire;

import com.finsync.bsync_atm.logic.service.AtmSessionManager;
import com.finsync.bsync_atm.ui.util.AtmMessageBox;

public class Footer extends HtmlMacroComponent {

	private static final long serialVersionUID = -9184500394397278221L;

	// Footer macro component
	public Footer() {
		setMacroURI("/WEB-INF/macros/footer.zul");
	}

	@Override
	public void afterCompose() {
		super.afterCompose();

		// Autonomous Session Logic
		updateExitButtonVisibility();

		// Wire up the internal exit button via lookup since @Wire in Macro might be
		// tricky
		// without IdSpace on the macro itself, but let's try standard wiring or just
		// getFellow
		Component exitBtn = this.getFellowIfAny("exitBtn");
		if (exitBtn != null) {
			// Remove existing forward if we want to handle it directly here,
			// or just listen to the forwarded event 'onExit'
			this.addEventListener("onExit", this::handleExit);
		}
	}

	private void updateExitButtonVisibility() {
		Component exitBtn = this.getFellowIfAny("exitBtn");
		if (exitBtn != null) {
			// Check if we have a valid session token
			boolean isLoggedIn = AtmSessionManager.getInstance().getSessionToken() != null
					&& !AtmSessionManager.getInstance().getSessionToken().isEmpty();

			exitBtn.setVisible(isLoggedIn);
		}
	}

	public void handleExit(Event event) {
		AtmMessageBox.showConfirm("Are you sure you want to end your session?", "Confirm Exit", evt -> {
			if (AtmMessageBox.ON_YES.equals(evt.getName())) {
				// Clear session
				AtmSessionManager.getInstance().clearSession();
				// Redirect to language selection (start)
				Executions.sendRedirect("select-language.zul");
			}
		});
	}
}
