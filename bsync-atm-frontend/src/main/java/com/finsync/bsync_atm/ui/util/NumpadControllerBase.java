package com.finsync.bsync_atm.ui.util;

import com.finsync.bsync_atm.ui.macros.Numpad;
import org.zkoss.zk.ui.event.Event;

/**
 * Generic numpad controller for managing numpad interactions across composers.
 * Provides:
 * - Centralized numpad target management
 * - Reusable event handlers for focus/click events
 * - Input normalization after numpad input
 * - Composable formatter application
 */
public class NumpadControllerBase {
    
    private final Numpad numpad;
    private InputFormatter inputFormatter;
    private String currentTargetId;

    public NumpadControllerBase(Numpad numpad) {
        this.numpad = numpad;
        this.inputFormatter = InputFormatter.digitsOnly(); // Default: digits only
    }

    /**
     * Set the current target textbox for numpad input
     */
    public void setTarget(String targetId) {
        if (numpad != null) {
            numpad.setDynamicProperty("targetId", targetId);
            this.currentTargetId = targetId;
        }
    }

    /**
     * Get the current target textbox ID
     */
    public String getCurrentTargetId() {
        return currentTargetId;
    }

    /**
     * Generic handler for input box focus/click events
     */
    public void onInputBoxActivate(String targetId, Event event) {
        setTarget(targetId);
    }

    /**
     * Set custom formatter for input normalization
     * Used after numpad input to apply transformations
     */
    public NumpadControllerBase withFormatter(InputFormatter formatter) {
        this.inputFormatter = formatter;
        return this;
    }

    /**
     * Set formatter by predefined type
     */
    public NumpadControllerBase withPinFormatter() {
        this.inputFormatter = InputFormatter.digitsOnly()
                .chain(InputFormatter.maxLength(4));
        return this;
    }

    public NumpadControllerBase withAmountFormatter() {
        this.inputFormatter = InputFormatter.digitsOnly()
                .chain(InputFormatter.amountFormat());
        return this;
    }

    public NumpadControllerBase withAccountFormatter() {
        this.inputFormatter = InputFormatter.accountNumberFormat();
        return this;
    }

    public NumpadControllerBase withCardFormatter() {
        this.inputFormatter = InputFormatter.cardNumberFormat();
        return this;
    }

    /**
     * Get the current formatter
     */
    public InputFormatter getFormatter() {
        return inputFormatter;
    }

    /**
     * Apply formatter to input value
     */
    public String formatInput(String value) {
        return inputFormatter.format(value);
    }
}

