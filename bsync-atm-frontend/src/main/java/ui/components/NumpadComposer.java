package ui.components;

import org.zkoss.zk.ui.Component;
import org.zkoss.zk.ui.event.Event;
import org.zkoss.zk.ui.event.Events;
import org.zkoss.zk.ui.select.SelectorComposer;
import org.zkoss.zk.ui.select.annotation.Listen;
import org.zkoss.zul.Button;
import org.zkoss.zul.Textbox;

/**
 * Smart Numpad Component
 * Automatically updates the target textbox and fires optional events for custom handling
 */
public class NumpadComposer extends SelectorComposer<Component> {
	private static final long serialVersionUID = 1L;

	@Listen("onClick = button")
	public void onButtonClick(Event event) {
		Button button = (Button) event.getTarget();
		String value = button.getLabel();

		// Get targetId dynamically from the parent macro component's attribute
		// This allows the target to be changed at runtime
		String targetId = null;
		Component parent = getSelf().getParent();
		
		if (parent != null) {
			targetId = (String) parent.getAttribute("targetId");
			System.out.println("Reading targetId from parent: " + targetId);
		}
		
		// Fallback: check self if parent doesn't have it
		if (targetId == null) {
			targetId = (String) getSelf().getAttribute("targetId");
			System.out.println("Reading targetId from self: " + targetId);
		}
		
		if (targetId == null || targetId.trim().isEmpty()) {
			System.err.println("Numpad: No targetId specified!");
			return;
		}

		// Find the window that contains both the numpad and the target textbox
		Component window = getSelf();
		while (window != null && !(window instanceof org.zkoss.zul.Window)) {
			window = window.getParent();
		}
		
		if (window == null) {
			System.err.println("Numpad: Could not find parent window!");
			return;
		}

		// Find the target textbox
		Component targetComp = window.getFellowIfAny(targetId);
		if (!(targetComp instanceof Textbox)) {
			System.err.println("Numpad: Target component '" + targetId + "' is not a Textbox, found: " + 
				(targetComp != null ? targetComp.getClass().getSimpleName() : "null"));
			return;
		}
		
		Textbox textbox = (Textbox) targetComp;
		System.out.println("Numpad updating textbox: " + targetId + " with value: " + value);
		
		// Handle the input automatically
		if ("⌫".equals(value)) {
			// Handle backspace
			String currentValue = textbox.getValue();
			if (currentValue != null && !currentValue.isEmpty()) {
				textbox.setValue(currentValue.substring(0, currentValue.length() - 1));
			}
		} else {
			// Add the number to the input
			String currentValue = textbox.getValue() != null ? textbox.getValue() : "";
			textbox.setValue(currentValue + value);
		}
		
		// Fire optional custom event on the target textbox for additional handling
		// This allows pages to listen to specific textbox events if needed
		Events.postEvent(new Event("onNumpadInput", targetComp, value));
	}
}
