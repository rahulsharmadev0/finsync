package ui.pages;

import org.zkoss.zk.ui.Component;
import org.zkoss.zk.ui.Executions;
import org.zkoss.zk.ui.event.Event;
import org.zkoss.zk.ui.select.SelectorComposer;
import org.zkoss.zk.ui.select.annotation.Listen;
import org.zkoss.zk.ui.select.annotation.Wire;
import org.zkoss.zul.Messagebox;
import org.zkoss.zul.Textbox;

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
			System.out.println("===== Switching Numpad Target =====");
			System.out.println("Component type: " + mainNumpad.getClass().getName());
			System.out.println("Component ID: " + mainNumpad.getId());
			System.out.println("New target: " + targetId);
			
			// Update the targetId attribute on the numpad macro component
			mainNumpad.setAttribute("targetId", targetId);
			
			// Also try to find and update the inner vlayout if it exists
			if (mainNumpad.getFirstChild() != null) {
				Component inner = mainNumpad.getFirstChild();
				System.out.println("Inner component type: " + inner.getClass().getName());
				inner.setAttribute("targetId", targetId);
			}
			
			currentTargetId = targetId;
			System.out.println("Attribute set successfully");
			System.out.println("===================================");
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
		String key = (String) event.getData();
		String value = cardNumberBox.getValue();
		
		// Remove all non-digits for formatting
		String digitsOnly = value.replaceAll("[^0-9]", "");
		
		// Limit to 16 digits
		if (digitsOnly.length() > 16) {
			digitsOnly = digitsOnly.substring(0, 16);
		}
		
		// Format with dashes every 4 digits
		StringBuilder formatted = new StringBuilder();
		for (int i = 0; i < digitsOnly.length(); i++) {
			if (i > 0 && i % 4 == 0) {
				formatted.append(" - ");
			}
			formatted.append(digitsOnly.charAt(i));
		}
		cardNumberBox.setValue(formatted.toString());
		
		System.out.println("Card Number: " + cardNumberBox.getValue());
	}

	/**
	 * Listen to numpad input on expiry field
	 * Automatically format as MM/YYYY
	 */
	@Listen("onNumpadInput = #expiryBox")
	public void onExpiryInput(Event event) {
		String key = (String) event.getData();
		String value = expiryBox.getValue();
		
		// Remove all non-digits
		String digitsOnly = value.replaceAll("[^0-9]", "");
		
		// Limit to 6 digits (MMYYYY)
		if (digitsOnly.length() > 6) {
			digitsOnly = digitsOnly.substring(0, 6);
		}
		
		// Format as MM/YYYY
		if (digitsOnly.length() >= 2) {
			String formatted = digitsOnly.substring(0, 2);
			if (digitsOnly.length() > 2) {
				formatted += "/" + digitsOnly.substring(2);
			}
			expiryBox.setValue(formatted);
		}
		
		System.out.println("Expiry: " + expiryBox.getValue());
	}

	/**
	 * Listen to numpad input on CVV field
	 * Limit to 3 digits
	 */
	@Listen("onNumpadInput = #cvvBox")
	public void onCvvInput(Event event) {
		String key = (String) event.getData();
		String value = cvvBox.getValue();
		
		// Remove non-digits
		String digitsOnly = value.replaceAll("[^0-9]", "");
		
		// Limit to 3 digits
		if (digitsOnly.length() > 3) {
			digitsOnly = digitsOnly.substring(0, 3);
		}
		
		cvvBox.setValue(digitsOnly);
		System.out.println("CVV entered");
	}

	/**
	 * Handle verify button click
	 */
	@Listen("onClick = #verifyBtn")
	public void onVerify(Event event) {
		String cardNum = cardNumberBox.getValue();
		String exp = expiryBox.getValue();
		String cvvVal = cvvBox.getValue();
		
		// Remove formatting for validation
		String cardDigits = cardNum.replaceAll("[^0-9]", "");
		String expiryDigits = exp.replaceAll("[^0-9]", "");
		
		// Basic validation
		if (cardDigits.length() != 16) {
			Messagebox.show("Please enter a valid 16-digit card number", "Validation Error", 
				Messagebox.OK, Messagebox.ERROR);
			return;
		}
		
		if (expiryDigits.length() != 6) {
			Messagebox.show("Please enter a valid expiry date (MM/YYYY)", "Validation Error", 
				Messagebox.OK, Messagebox.ERROR);
			return;
		}
		
		if (cvvVal.length() != 3) {
			Messagebox.show("Please enter a valid 3-digit CVV", "Validation Error", 
				Messagebox.OK, Messagebox.ERROR);
			return;
		}
		
		// Validate expiry date
		int month = Integer.parseInt(expiryDigits.substring(0, 2));
		int year = Integer.parseInt(expiryDigits.substring(2));
		
		if (month < 1 || month > 12) {
			Messagebox.show("Invalid expiry month (01-12)", "Validation Error", 
				Messagebox.OK, Messagebox.ERROR);
			return;
		}
		
		// Check if card is expired
		int currentYear = 2025;
		int currentMonth = 11; // November
		
		if (year < currentYear || (year == currentYear && month < currentMonth)) {
			Messagebox.show("Card has expired", "Validation Error", 
				Messagebox.OK, Messagebox.ERROR);
			return;
		}
		
		// TODO: Add actual card verification logic here
		// For now, show success message
		Messagebox.show("Card verification successful!\n\nCard: " + cardNum + "\nExpiry: " + exp, 
			"Success", Messagebox.OK, Messagebox.INFORMATION, 
			new org.zkoss.zk.ui.event.EventListener<Event>() {
				@Override
				public void onEvent(Event evt) throws Exception {
					// Redirect to next page or dashboard
					// Executions.sendRedirect("dashboard.zul");
				}
			});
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
