package com.finsync.bsync_atm.ui.pages;

import org.zkoss.zk.ui.Component;
import org.zkoss.zk.ui.event.Events;
import org.zkoss.zk.ui.select.SelectorComposer;
import org.zkoss.zk.ui.select.annotation.Wire;
import org.zkoss.zul.Textbox;
import org.zkoss.zul.Window;
import com.finsync.bsync_atm.ui.macros.Numpad;

public class FundTransferComposer extends SelectorComposer<Component> {

	private static final long serialVersionUID = 7728479152062586448L;

	@Wire
	private Numpad mainNumpad;

	@Wire
	private Window keyboardWin;

	// We can't wire mainKeyboard directly if it's inside another generic Window
	// textually without include
	// But we can find it dynamically.

	@Wire
	private Textbox accountNumberBox;

	@Wire
	private Textbox ifscCodeBox;

	@Override
	public void doAfterCompose(Component comp) throws Exception {
		super.doAfterCompose(comp);

		// Add listeners for Account Number (Numpad)
		accountNumberBox.addEventListener(Events.ON_FOCUS, event -> {
			showNumpad();
			setNumpadTarget("accountNumberBox");
		});
		accountNumberBox.addEventListener(Events.ON_CLICK, event -> {
			showNumpad();
			setNumpadTarget("accountNumberBox");
		});

		// Add listeners for IFSC (Keyboard)
		ifscCodeBox.addEventListener(Events.ON_FOCUS, event -> {
			showKeyboard();
			setKeyboardTarget("ifscCodeBox");
		});
		ifscCodeBox.addEventListener(Events.ON_CLICK, event -> {
			showKeyboard();
			setKeyboardTarget("ifscCodeBox");
		});

		// Initial State
		showNumpad();
		accountNumberBox.setFocus(true);
		setNumpadTarget("accountNumberBox");
	}

	private void setNumpadTarget(String targetId) {
		if (mainNumpad != null) {
			mainNumpad.setDynamicProperty("targetId", targetId);
		}
	}

	private void setKeyboardTarget(String targetId) {
		// mainKeyboard is inside keyboardWin
		Component keyboard = keyboardWin.getFellowIfAny("mainKeyboard");
		if (keyboard instanceof org.zkoss.zk.ui.HtmlMacroComponent) {
			((org.zkoss.zk.ui.HtmlMacroComponent) keyboard).setDynamicProperty("targetId", targetId);
		}
	}

	private void showNumpad() {
		mainNumpad.setVisible(true);
		if (keyboardWin.isVisible()) {
			keyboardWin.setVisible(false);
		}
	}

	private void showKeyboard() {
		mainNumpad.setVisible(false);
		keyboardWin.setVisible(true);
		try {
			keyboardWin.doOverlapped();
		} catch (Exception e) {
			// Ignore
		}
	}
}
