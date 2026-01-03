package com.finsync.bsync_atm.ui.pages;

import org.springframework.beans.factory.annotation.Autowired;
import org.zkoss.zk.ui.Component;
import org.zkoss.zk.ui.Executions;
import org.zkoss.zk.ui.select.SelectorComposer;
import org.zkoss.zk.ui.select.annotation.Wire;
import org.zkoss.zul.Label;

import com.finsync.bsync_atm.logic.service.AtmSessionManager;
import com.finsync.bankingsystem.gateway.grpc.atm.AuthInitResponse;

/**
 * Welcome page (Main Menu) composer - displays user information after successful authentication.
 * This serves as the main menu where user can choose transaction type.
 */
public class WelcomeComposer extends SelectorComposer<Component> {
	private static final long serialVersionUID = 1L;

	@Wire
	private Label welcomeLabel;
	
	@Wire
	private Label accountNumberLabel;
	
	@Wire
	private Label ifscCodeLabel;

	@Autowired
	private AtmSessionManager atmSessionManager;

	@Override
	public void doAfterCompose(Component comp) throws Exception {
		super.doAfterCompose(comp);
		
		// Check if user is authenticated
		if (!atmSessionManager.isAuthenticated()) {
			// User not authenticated, redirect to login
			Executions.sendRedirect("virtual-card-login.zul");
			return;
		}
		
		// Get user information from auth response
		AuthInitResponse authResponse = atmSessionManager.getAuthResponse();
		
		if (authResponse != null) {
			// Update UI with user information
			if (welcomeLabel != null) {
				welcomeLabel.setValue("Welcome, " + authResponse.getCardHolderName());
			}
			
			if (accountNumberLabel != null) {
				accountNumberLabel.setValue("Account: " + authResponse.getAccountNumber());
			}
			
			if (ifscCodeLabel != null) {
				ifscCodeLabel.setValue("Card: " + authResponse.getMaskedCardNumber());
			}
		}
	}
}
