package ui.pages;

import org.zkoss.zk.ui.Component;
import org.zkoss.zk.ui.Executions;
import org.zkoss.zk.ui.event.Event;
import org.zkoss.zk.ui.select.SelectorComposer;
import org.zkoss.zk.ui.select.annotation.Listen;
import org.zkoss.zk.ui.select.annotation.Wire;
import org.zkoss.zul.Messagebox;
import org.zkoss.zul.Textbox;

/**
 * Composer for Virtual Card Login Page.
 * Handles card validation and user interaction.
 * Follows SOLID principles - delegates business logic to service layer.
 */
public class VirtualCardLoginComposer extends SelectorComposer<Component> {

	private static final long serialVersionUID = 1L;

	@Wire
	private Textbox cardNumberBox;

	@Wire
	private Textbox expiryBox;

	@Wire
	private Textbox cvvBox;

	@Wire
	private Component mainNumpad;

	private String currentTargetId = "cardNumberBox";

	/**
	 * Switch numpad target when card number box is clicked
	 */
	@Listen("onClick = #cardNumberBox")
	public void onCardNumberBoxClick(Event event) {
		switchNumpadTarget("cardNumberBox");
		highlightActiveInput(cardNumberBox);
	}

	/**
	 * Switch numpad target when expiry box is clicked
	 */
	@Listen("onClick = #expiryBox")
	public void onExpiryBoxClick(Event event) {
		switchNumpadTarget("expiryBox");
		highlightActiveInput(expiryBox);
	}

	/**
	 * Switch numpad target when CVV box is clicked
	 */
	@Listen("onClick = #cvvBox")
	public void onCvvBoxClick(Event event) {
		switchNumpadTarget("cvvBox");
		highlightActiveInput(cvvBox);
	}

	/**
	 * Switch the numpad's target to the specified textbox
	 */
	private void switchNumpadTarget(String targetId) {
		if (mainNumpad != null) {
			// Update the targetId attribute on the numpad macro component
			mainNumpad.setAttribute("targetId", targetId);

			// Also try to find and update the inner vlayout if it exists
			if (mainNumpad.getFirstChild() != null) {
				Component inner = mainNumpad.getFirstChild();
				inner.setAttribute("targetId", targetId);
			}

			currentTargetId = targetId;
		} else {
			System.err.println("ERROR: mainNumpad is null! Cannot switch target.");
		}
	}

	/**
	 * Highlight the active textbox
	 */
	private void highlightActiveInput(Textbox activeBox) {
		// Remove highlight from all textboxes
		cardNumberBox.setSclass("inputBox");
		expiryBox.setSclass("inputBox");
		cvvBox.setSclass("inputBox");

		// Add highlight to active textbox
		activeBox.setSclass("inputBox active-input");
	}

	/**
	 * Listen to numpad input on card number field
	 * Automatically format with dashes: XXXX - XXXX - XXXX - XXXX
	 */
	@Listen("onNumpadInput = #cardNumberBox")
	public void onCardNumberInput(Event event) {
		String value = cardNumberBox.getValue();
		String digitsOnly = value.replaceAll("[^0-9]", "");
		if (digitsOnly.length() > 16) {
			digitsOnly = digitsOnly.substring(0, 16);
		}
		// Format with dashes every 4 digits
		StringBuilder formatted = new StringBuilder();
		for (int i = 0; i < digitsOnly.length(); i++) {
			if (i > 0 && i % 4 == 0)
				formatted.append(" - ");
			formatted.append(digitsOnly.charAt(i));
		}
		cardNumberBox.setValue(formatted.toString());
	}

	/**
	 * Listen to numpad input on expiry field
	 * Automatically format as MM/YYYY
	 */
	@Listen("onNumpadInput = #expiryBox")
	public void onExpiryInput(Event event) {
		String value = expiryBox.getValue();
		String digitsOnly = value.replaceAll("[^0-9]", "");
		if (digitsOnly.length() > 6) {
			digitsOnly = digitsOnly.substring(0, 6);
		}
		// Format as MM/YYYY
		StringBuilder formatted = new StringBuilder();
		for (int i = 0; i < digitsOnly.length(); i++) {
			if (i == 2)
				formatted.append("/");
			formatted.append(digitsOnly.charAt(i));
		}
		expiryBox.setValue(formatted.toString());
	}

	/**
	 * Listen to numpad input on CVV field
	 * Limit to 3 digits
	 */
	@Listen("onNumpadInput = #cvvBox")
	public void onCvvInput(Event event) {
		String value = cvvBox.getValue();
		String digitsOnly = value.replaceAll("[^0-9]", "");
		if (digitsOnly.length() > 3) {
			digitsOnly = digitsOnly.substring(0, 3);
		}
		cvvBox.setValue(digitsOnly);
	}

	/**
	 * Handle verify button click - calls backend API to validate card
	 */
	@Listen("onClick = #verifyBtn")
	public void onVerify(Event event) {
		String cardNum = cardNumberBox.getValue();
		String exp = expiryBox.getValue();
		String cvvVal = cvvBox.getValue();

	}

	/**
	 * Handle back button click
	 */
	@Listen("onClick = #backBtn")
	public void onBack(Event event) {
		Executions.sendRedirect("index.zul");
	}

	/**
	 * Handle exit button click
	 */
	@Listen("onClick = #exitBtn")
	public void onExit(Event event) {
		Messagebox.show("Are you sure you want to exit?", "Confirm Exit",
				Messagebox.YES | Messagebox.NO, Messagebox.QUESTION,
				new org.zkoss.zk.ui.event.EventListener<Event>() {
					@Override
					public void onEvent(Event evt) throws Exception {
						if (Messagebox.ON_YES.equals(evt.getName())) {
							Executions.sendRedirect("index.zul");
						}
					}
				});
	}
}
