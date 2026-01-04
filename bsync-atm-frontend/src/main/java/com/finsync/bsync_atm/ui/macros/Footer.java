package com.finsync.bsync_atm.ui.macros;

import org.springframework.context.ApplicationContext;
import org.springframework.web.context.ContextLoader;
import org.zkoss.zk.ui.Component;
import org.zkoss.zk.ui.Executions;
import org.zkoss.zk.ui.HtmlMacroComponent;
import org.zkoss.zk.ui.event.Event;

import org.zkoss.zk.ui.select.annotation.Wire;
import org.zkoss.zul.Label;

import com.finsync.bsync_atm.logic.service.IAtmSessionManager;
import com.finsync.bsync_atm.ui.util.AtmMessageBox;

public class Footer extends HtmlMacroComponent {

	private static final long serialVersionUID = -9184500394397278221L;

	private IAtmSessionManager atmSessionManager;

	@Wire
	private Label location, atmId;

	// Footer macro component
	public Footer() {
		setMacroURI("/WEB-INF/macros/footer.zul");
	}

	@Override
	public void afterCompose() {
		super.afterCompose();

		// Manually get Spring bean since @Autowired doesn't work on HtmlMacroComponent
		try {
			ApplicationContext context = ContextLoader.getCurrentWebApplicationContext();
			if (context != null && atmSessionManager == null) {
				atmSessionManager = context.getBean(IAtmSessionManager.class);
			}
		} catch (Exception e) {
			// Spring context not available yet
			atmSessionManager = null;
		}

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
		if (exitBtn != null && atmSessionManager != null) {
			// Check if we have a valid session token
			boolean isLoggedIn = atmSessionManager.getSessionToken() != null
					&& !atmSessionManager.getSessionToken().isEmpty();

			exitBtn.setVisible(isLoggedIn);
		}
	}

	public void handleExit(Event event) {
		AtmMessageBox.showConfirm("Are you sure you want to end your session?", "Confirm Exit", evt -> {
			if (AtmMessageBox.ON_YES.equals(evt.getName())) {
				// Clear session
				atmSessionManager.clearSession();
				// Redirect to language selection (start)
				Executions.sendRedirect("select-language.zul");
			}
		});
	}
}
