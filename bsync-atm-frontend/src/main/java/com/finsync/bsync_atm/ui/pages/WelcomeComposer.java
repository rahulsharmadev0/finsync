package com.finsync.bsync_atm.ui.pages;

import org.zkoss.zk.ui.Component;
import org.zkoss.zk.ui.Executions;
import org.zkoss.zk.ui.select.SelectorComposer;
import org.zkoss.zk.ui.select.annotation.Wire;
import org.zkoss.zul.Label;

import com.finsync.bsync_atm.logic.service.AtmSessionManager;
import com.finsync.bsync_atm.logic.service.GatewayGrpcClient.AuthInitResponseDTO;

/**
 * Welcome page composer - displays user information after successful authentication
 */
public class WelcomeComposer extends SelectorComposer<Component> {
	private static final long serialVersionUID = 1L;

	@Wire
	private Label welcomeLabel;
	
	@Wire
	private Label accountNumberLabel;
	
	@Wire
	private Label ifscCodeLabel;

	@Override
	public void doAfterCompose(Component comp) throws Exception {
		super.doAfterCompose(comp);
		
		// Check if user is authenticated
		AtmSessionManager sessionManager = AtmSessionManager.getInstance();
		
		if (!sessionManager.isAuthenticated()) {
			// User not authenticated, redirect to login
			Executions.sendRedirect("virtual-card-login.zul");
			return;
		}
		
		// Get user information from session
		AuthInitResponseDTO cardInfo = sessionManager.getGrpcCardInfo();
		
		if (cardInfo != null) {
			// Update UI with user information
			if (welcomeLabel != null) {
				welcomeLabel.setValue("Welcome, " + cardInfo.cardHolderName());
			}
			
			if (accountNumberLabel != null) {
				accountNumberLabel.setValue("Account: " + cardInfo.accountNumber());
			}
			
			if (ifscCodeLabel != null) {
				ifscCodeLabel.setValue("Card: " + cardInfo.cardNumber());
			}
		}
	}
}

