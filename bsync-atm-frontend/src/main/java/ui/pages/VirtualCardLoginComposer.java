package ui.pages;


import org.zkoss.zk.ui.Component;
import org.zkoss.zk.ui.Executions;
import org.zkoss.zk.ui.event.Event;
import org.zkoss.zk.ui.select.SelectorComposer;
import org.zkoss.zk.ui.select.annotation.Listen;
import org.zkoss.zk.ui.select.annotation.Wire;
import org.zkoss.zul.Messagebox;
import org.zkoss.zul.Textbox;

import logic.dto.AuthInitDto.AuthInitResponse;
import logic.exception.AuthenticationException;
import logic.exception.NetworkException;
import logic.exception.ValidationException;
import logic.service.AtmAuthService;
import logic.service.SessionManager;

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
	
	// Services - Dependency Injection pattern
	private final AtmAuthService authService;
	private final SessionManager sessionManager;
	
	private String currentTargetId = "cardNumberBox";
	
	public VirtualCardLoginComposer() {
		this.authService = AtmAuthService.getInstance();
		this.sessionManager = SessionManager.getInstance();
	}
	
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
	 * Handle verify button click - calls backend API to validate card
	 */
	@Listen("onClick = #verifyBtn")
	public void onVerify(Event event) {
		String cardNum = cardNumberBox.getValue();
		String exp = expiryBox.getValue();
		String cvvVal = cvvBox.getValue();
		
		// Validate inputs are not empty
		if (cardNum == null || cardNum.trim().isEmpty()) {
			Messagebox.show("Please enter card number", "Validation Error", 
				Messagebox.OK, Messagebox.ERROR);
			return;
		}
		
		if (exp == null || exp.trim().isEmpty()) {
			Messagebox.show("Please enter expiry date", "Validation Error", 
				Messagebox.OK, Messagebox.ERROR);
			return;
		}
		
		if (cvvVal == null || cvvVal.trim().isEmpty()) {
			Messagebox.show("Please enter CVV", "Validation Error", 
				Messagebox.OK, Messagebox.ERROR);
			return;
		}
		
		// Call backend API through service layer
		try {
			// Step 1: Validate card with backend
			AuthInitResponse response = authService.validateCard(cardNum, exp, cvvVal);
			
			// Step 2: Store card info in session
			sessionManager.storeCardInfo(response, cardNum);
			
			// Step 3: Show success and card holder info
			String message = "Card Verified Successfully!\n\n" +
							"Card Holder: " + response.getCardHolderName() + "\n" +
							"Account Type: " + response.getAccountType() + "\n" +
							"Account Number: " + response.getAccountNumber() + "\n" +
							"Card Type: " + response.getCardType();
			
			Messagebox.show(message, "Card Verified", 
				Messagebox.OK, Messagebox.INFORMATION, 
				new org.zkoss.zk.ui.event.EventListener<Event>() {
					@Override
					public void onEvent(Event evt) throws Exception {
						// Step 4: Redirect to PIN entry page
						Executions.sendRedirect("index.zul");
					}
				});
			
		} catch (ValidationException e) {
			// Validation errors - show user-friendly message
			Messagebox.show(e.getMessage(), "Validation Error", 
				Messagebox.OK, Messagebox.ERROR);
			
		} catch (AuthenticationException e) {
			// Authentication failed - card not valid
			Messagebox.show("Card validation failed:\n" + e.getMessage(), 
				"Authentication Error", Messagebox.OK, Messagebox.ERROR);
			
		} catch (NetworkException e) {
			// Network error - cannot reach backend
			Messagebox.show("Network error occurred:\n" + e.getMessage() + 
				"\n\nPlease check your connection and try again.", 
				"Network Error", Messagebox.OK, Messagebox.ERROR);
			
		} catch (Exception e) {
			// Unexpected error
			e.printStackTrace();
			Messagebox.show("An unexpected error occurred:\n" + e.getMessage(), 
				"Error", Messagebox.OK, Messagebox.ERROR);
		}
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
