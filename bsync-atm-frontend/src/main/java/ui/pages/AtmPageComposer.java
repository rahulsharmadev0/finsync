package ui.pages;

import org.zkoss.zk.ui.Component;
import org.zkoss.zk.ui.event.Event;
import org.zkoss.zk.ui.select.SelectorComposer;
import org.zkoss.zk.ui.select.annotation.Listen;

public class AtmPageComposer extends SelectorComposer<Component> {

	private static final long serialVersionUID = 1L;

	/**
	 * Optional: Listen to numpad input on specific textbox for custom validation/logic
	 * The textbox is already updated automatically by the numpad component
	 */
	@Listen("onNumpadInput = #inputBox")
	public void onPinInput(Event event) {
		String key = (String) event.getData();
		System.out.println("PIN input received: " + key);
	}

	/**
	 * Optional: Listen to numpad input on amount textbox
	 */
	@Listen("onNumpadInput = #amountBox")
	public void onAmountInput(Event event) {
		String key = (String) event.getData();
		System.out.println("Amount input received: " + key);
	}

}
