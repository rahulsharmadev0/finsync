package ui.pages;

import org.zkoss.zk.ui.Component;
import org.zkoss.zk.ui.Executions;
import org.zkoss.zk.ui.event.Event;
import org.zkoss.zk.ui.select.SelectorComposer;
import org.zkoss.zk.ui.select.annotation.Listen;
import org.zkoss.zk.ui.select.annotation.Wire;
import org.zkoss.zul.Label;
import org.zkoss.zul.Messagebox;
import org.zkoss.zul.Textbox;
import org.zkoss.zul.Window;

import com.bsync.atm.dto.PinVerificationDto.PinVerificationResponse;
import com.bsync.atm.exception.AuthenticationException;
import com.bsync.atm.exception.NetworkException;
import com.bsync.atm.exception.ValidationException;
import com.bsync.atm.service.AtmAuthService;
import com.bsync.atm.service.SessionManager;

/**
 * Composer for ATM Main Page (PIN Entry).
 * Handles PIN verification and session creation.
 * Follows SOLID principles.
 */
public class AtmPageComposer extends SelectorComposer<Component> {
	private static final long serialVersionUID = 1L;
	
	@Wire
	private Window mainWin;
	
	@Wire
	private Textbox inputBox;
	
	@Wire
	private Textbox amountBox;
	
	@Wire
	private Label accHolder;
	
	// Services
	private final AtmAuthService authService;
	private final SessionManager sessionManager;
	
	public AtmPageComposer() {
		this.authService = AtmAuthService.getInstance();
		this.sessionManager = SessionManager.getInstance();
	}
	
	@Override
	public void doAfterCompose(Component comp) throws Exception {
		super.doAfterCompose(comp);
		
		// Check if card info is available from previous step
		if (sessionManager.hasCardInfo()) {
			// Display card holder name
			if (accHolder != null) {
				accHolder.setValue(sessionManager.getCardHolderName());
			}
		}
	}
	
	/**
	 * Listen to numpad input on PIN textbox
	 * Limit to 4-6 digits
	 */
	@Listen("onNumpadInput = #inputBox")
	public void onPinInput(Event event) {
		String value = inputBox.getValue();
		
		// Remove non-digits
		String digitsOnly = value.replaceAll("[^0-9]", "");
		
		// Limit to 6 digits
		if (digitsOnly.length() > 6) {
			digitsOnly = digitsOnly.substring(0, 6);
		}
		
		inputBox.setValue(digitsOnly);
	}

	/**
	 * Listen to numpad input on amount textbox
	 * Format as currency
	 */
	@Listen("onNumpadInput = #amountBox")
	public void onAmountInput(Event event) {
		String value = amountBox.getValue();
		
		// Remove non-digits
		String digitsOnly = value.replaceAll("[^0-9]", "");
		
		// Limit to reasonable amount (e.g., 999999)
		if (digitsOnly.length() > 6) {
			digitsOnly = digitsOnly.substring(0, 6);
		}
		
		amountBox.setValue(digitsOnly);
	}
	
	/**
	 * Handle PIN verification when Enter/Submit is clicked
	 */
	@Listen("onClick = #enterBtn")
	public void onEnter(Event event) {
		String pin = inputBox.getValue();
		
		if (pin == null || pin.trim().isEmpty()) {
			Messagebox.show("Please enter your PIN", "Validation Error", 
				Messagebox.OK, Messagebox.ERROR);
			return;
		}
		
		// Check if card info is available
		if (!sessionManager.hasCardInfo()) {
			Messagebox.show("Please validate your card first", "Error", 
				Messagebox.OK, Messagebox.ERROR,
				new org.zkoss.zk.ui.event.EventListener<Event>() {
					@Override
					public void onEvent(Event evt) throws Exception {
						Executions.sendRedirect("virtual-card-login.zul");
					}
				});
			return;
		}
		
		String cardNumber = sessionManager.getCardNumber();
		
		// Call backend API to verify PIN
		try {
			PinVerificationResponse response = authService.verifyPin(cardNumber, pin);
			
			// Create session
			sessionManager.createSession(response);
			
			// Show success message
			String message = "PIN Verified Successfully!\n\n" +
							"Welcome, " + response.getCardHolderName() + "\n" +
							"Session created successfully.";
			
			Messagebox.show(message, "Success", 
				Messagebox.OK, Messagebox.INFORMATION,
				new org.zkoss.zk.ui.event.EventListener<Event>() {
					@Override
					public void onEvent(Event evt) throws Exception {
						// Clear PIN field for security
						inputBox.setValue("");
						// TODO: Navigate to transaction menu
					}
				});
			
		} catch (ValidationException e) {
			Messagebox.show(e.getMessage(), "Validation Error", 
				Messagebox.OK, Messagebox.ERROR);
			
		} catch (AuthenticationException e) {
			Messagebox.show("PIN verification failed:\n" + e.getMessage(), 
				"Authentication Error", Messagebox.OK, Messagebox.ERROR);
			// Clear PIN for retry
			inputBox.setValue("");
			
		} catch (NetworkException e) {
			Messagebox.show("Network error occurred:\n" + e.getMessage(), 
				"Network Error", Messagebox.OK, Messagebox.ERROR);
			
		} catch (Exception e) {
			e.printStackTrace();
			Messagebox.show("An unexpected error occurred:\n" + e.getMessage(), 
				"Error", Messagebox.OK, Messagebox.ERROR);
		}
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
						// End session if exists
						if (sessionManager.hasActiveSession()) {
							try {
								authService.endSession(sessionManager.getSessionToken());
							} catch (Exception e) {
								System.err.println("Failed to end session: " + e.getMessage());
							}
						}
						
						// Clear session data
						sessionManager.clearSession();
						
						// Redirect to card login
						Executions.sendRedirect("virtual-card-login.zul");
					}
				}
			});
	}
}