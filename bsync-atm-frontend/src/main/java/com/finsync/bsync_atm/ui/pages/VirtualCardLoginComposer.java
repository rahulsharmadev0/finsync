package com.finsync.bsync_atm.ui.pages;

import org.zkoss.zk.ui.Component;
import org.zkoss.zk.ui.Executions;
import org.zkoss.zk.ui.HtmlMacroComponent;
import org.zkoss.zk.ui.event.Event;
import org.zkoss.zk.ui.select.SelectorComposer;
import org.zkoss.zk.ui.select.annotation.Listen;
import org.zkoss.zk.ui.select.annotation.Wire;
import org.zkoss.zul.Messagebox;
import org.zkoss.zul.Textbox;

import com.finsync.bsync_atm.ui.macros.Numpad;

/**
 * Virtual Card Login page — composer explicitly sets numpad's target via
 * setDynamicProperty.
 */
public class VirtualCardLoginComposer extends SelectorComposer<Component> {

	private static final long serialVersionUID = 5615908697032033855L;

	@Wire
	private Textbox cardNumberBox;
	@Wire
	private Textbox expiryBox;
	@Wire
	private Textbox cvvBox;
	@Wire
	private Numpad mainNumpad; 


	private void setNumpadTarget(String targetId) {
		mainNumpad.setDynamicProperty("targetId", targetId);
	}

	
	@Listen("onClick = #cardNumberBox; onFocus = #cardNumberBox")
	public void onCardNumberBoxActivate(Event event) {
		setNumpadTarget("cardNumberBox");
	}

	@Listen("onClick = #expiryBox; onFocus = #expiryBox")
	public void onExpiryBoxActivate(Event event) {
		setNumpadTarget("expiryBox");

	}

	@Listen("onClick = #cvvBox; onFocus = #cvvBox")
	public void onCvvBoxActivate(Event event) {
		setNumpadTarget("cvvBox");
	}

	// --------------------------------------------------------------------
	// Numpad input handlers (as you already had)
	// --------------------------------------------------------------------
	@Listen("onNumpadInput = #cardNumberBox")
	public void onCardNumberInput(Event event) {
		String value = cardNumberBox.getValue();
		String digitsOnly = value.replaceAll("[^0-9]", "");
		if (digitsOnly.length() > 16)
			digitsOnly = digitsOnly.substring(0, 16);
		StringBuilder formatted = new StringBuilder();
		for (int i = 0; i < digitsOnly.length(); i++) {
			if (i > 0 && i % 4 == 0)
				formatted.append(" - ");
			formatted.append(digitsOnly.charAt(i));
		}
		cardNumberBox.setValue(formatted.toString());
		System.out.println("Card Number: " + cardNumberBox.getValue());
	}

	@Listen("onNumpadInput = #expiryBox")
	public void onExpiryInput(Event event) {
		String value = expiryBox.getValue();
		String digitsOnly = value.replaceAll("[^0-9]", "");
		if (digitsOnly.length() > 6)
			digitsOnly = digitsOnly.substring(0, 6);
		if (digitsOnly.length() >= 2) {
			String formatted = digitsOnly.substring(0, 2);
			if (digitsOnly.length() > 2)
				formatted += "/" + digitsOnly.substring(2);
			expiryBox.setValue(formatted);
		}
		System.out.println("Expiry: " + expiryBox.getValue());
	}

	@Listen("onNumpadInput = #cvvBox")
	public void onCvvInput(Event event) {
		String value = cvvBox.getValue();
		String digitsOnly = value.replaceAll("[^0-9]", "");
		if (digitsOnly.length() > 3)
			digitsOnly = digitsOnly.substring(0, 3);
		cvvBox.setValue(digitsOnly);
		System.out.println("CVV entered: " + cvvBox.getValue());
	}

	// --------------------------------------------------------------------
	// Verify / nav handlers (unchanged)
	// --------------------------------------------------------------------
	@Listen("onClick = #verifyBtn")
	public void onVerify(Event event) {
		String cardNum = cardNumberBox.getValue();
		String exp = expiryBox.getValue();
		String cvvVal = cvvBox.getValue();

		String cardDigits = cardNum.replaceAll("[^0-9]", "");
		String expiryDigits = exp.replaceAll("[^0-9]", "");

		if (cardDigits.length() != 16) {
			Messagebox.show("Please enter a valid 16-digit card number", "Validation Error", Messagebox.OK,
					Messagebox.ERROR);
			return;
		}
		if (expiryDigits.length() != 6) {
			Messagebox.show("Please enter a valid expiry date (MM/YYYY)", "Validation Error", Messagebox.OK,
					Messagebox.ERROR);
			return;
		}
		if (cvvVal.length() != 3) {
			Messagebox.show("Please enter a valid 3-digit CVV", "Validation Error", Messagebox.OK, Messagebox.ERROR);
			return;
		}

		int month = Integer.parseInt(expiryDigits.substring(0, 2));
		int year = Integer.parseInt(expiryDigits.substring(2));

		if (month < 1 || month > 12) {
			Messagebox.show("Invalid expiry month (01-12)", "Validation Error", Messagebox.OK, Messagebox.ERROR);
			return;
		}

		int currentYear = 2025;
		int currentMonth = 11;
		if (year < currentYear || (year == currentYear && month < currentMonth)) {
			Messagebox.show("Card has expired", "Validation Error", Messagebox.OK, Messagebox.ERROR);
			return;
		}

		Messagebox.show("Card verification successful!\n\nCard: " + cardNum + "\nExpiry: " + exp, "Success",
				Messagebox.OK, Messagebox.INFORMATION, evt -> {
					// Executions.sendRedirect("dashboard.zul");
				});
	}

	@Listen("onClick = #backBtn")
	public void onBack(Event event) {
		Executions.sendRedirect("index.zul");
	}

	@Listen("onClick = #exitBtn")
	public void onExit(Event event) {
		Messagebox.show("Are you sure you want to exit?", "Confirm Exit", Messagebox.YES | Messagebox.NO,
				Messagebox.QUESTION, evt -> {
					if (Messagebox.ON_YES.equals(evt.getName()))
						Executions.sendRedirect("index.zul");
				});
	}
}
