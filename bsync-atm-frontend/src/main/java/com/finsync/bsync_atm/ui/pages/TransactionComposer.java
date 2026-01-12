package com.finsync.bsync_atm.ui.pages;

import org.zkoss.zk.ui.Component;
import org.zkoss.zk.ui.select.annotation.Wire;
import org.zkoss.zk.ui.select.annotation.WireVariable;

import com.finsync.bsync_atm.logic.exception.AuthenticationException;
import com.finsync.bsync_atm.logic.exception.NetworkException;
import com.finsync.bsync_atm.logic.service.PinEncryptionService;
import com.finsync.bsync_atm.ui.macros.Numpad;
import com.finsync.bsync_atm.ui.util.AtmMessageBox;

/**
 * Abstract base composer for transaction-related pages (Withdrawal, Transfer,
 * etc).
 * Centralizes common resources like Numpad handling, PIN encryption, and error
 * handling.
 */
public abstract class TransactionComposer extends BaseComposer<Component> {

    private static final long serialVersionUID = 1L;

    @WireVariable
    protected PinEncryptionService pinEncryptionService;

    @Wire
    protected Numpad mainNumpad;

    /**
     * Sets the target input field ID for the Numpad.
     */
    protected void setNumpadTarget(String targetId) {
        if (mainNumpad != null) {
            mainNumpad.setDynamicProperty("targetId", targetId);
        }
    }

    /**
     * Template method for executing transaction logic with standardized error
     * handling.
     * 
     * @param action The transaction logic to execute.
     */
    protected void executeTransaction(Runnable action) {
        try {
            action.run();
        } catch (Exception e) {
            handleTransactionError(e);
        }
    }

    /**
     * Encrypts the user PIN using the encryption service.
     * 
     * @param pin The raw PIN.
     * @return The encrypted PIN.
     * @throws Exception if encryption fails.
     */
    protected String encryptPin(String pin) throws Exception {
        return pinEncryptionService.encryptPin(pin);
    }

    /**
     * Centralized error handling for transaction operations.
     */
    protected void handleTransactionError(Exception e) {
        if (e instanceof AuthenticationException) {
            AtmMessageBox.showError("Authentication failed: " + e.getMessage(), "Error");
        } else if (e instanceof NetworkException) {
            AtmMessageBox.showError("Network error: " + e.getMessage(), "Error");
        } else {
            AtmMessageBox.showError("Error processing transaction: " + e.getMessage(), "Error");
            e.printStackTrace();
        }
    }
}
