package com.finsync.bsync_atm.ui.pages;

import org.zkoss.zk.ui.Component;
import org.zkoss.zk.ui.Executions;
import org.zkoss.zk.ui.select.SelectorComposer;
import org.zkoss.zk.ui.select.annotation.VariableResolver;
import org.zkoss.zk.ui.select.annotation.WireVariable;
import org.zkoss.zkplus.spring.DelegatingVariableResolver;

import com.finsync.bsync_atm.logic.service.IAtmSessionManager;

import lombok.extern.slf4j.Slf4j;

/**
 * Welcome page composer - routes to appropriate page based on ATM binding
 * state.
 * 
 * Flow:
 * - If ATM is bound → Customer can access (go to language selection)
 * - If ATM is NOT bound → Engineer must bind first (go to engineer login)
 */
@Slf4j
@VariableResolver(DelegatingVariableResolver.class)
public class WelcomeComposer extends SelectorComposer<Component> {

	private static final long serialVersionUID = 1L;

	@WireVariable
	private IAtmSessionManager atmSessionManager;

	@Override
	public void doAfterCompose(Component comp) throws Exception {
		super.doAfterCompose(comp);

		log.info("ATM Welcome page - checking binding state");

		// Check if ATM is bound to a server entity
		// If atmSessionManager is null (Spring didn't inject) or ATM not bound,
		// redirect to engineer login (safe default)
		if (atmSessionManager != null && atmSessionManager.isAtmBound()) {
			log.info("ATM is bound (ID: {}), allowing customer access",
					atmSessionManager.getBoundAtmId());
			// ATM is ready - redirect to customer flow
			Executions.sendRedirect("select-language.zul");
		} else {
			if (atmSessionManager == null) {
				log.warn("atmSessionManager is null - Spring bean not injected, redirecting to engineer login");
			} else {
				log.info("ATM is NOT bound, requiring engineer setup");
			}
			// ATM needs engineer binding - redirect to engineer login
			Executions.sendRedirect("/secure/login.zul");
		}
	}
}
