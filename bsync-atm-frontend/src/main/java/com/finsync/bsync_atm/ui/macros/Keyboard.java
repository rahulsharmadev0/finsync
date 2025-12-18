package com.finsync.bsync_atm.ui.macros;

import org.zkoss.zk.ui.*;
import org.zkoss.zk.ui.event.*;
import org.zkoss.zul.*;

public class Keyboard extends HtmlMacroComponent {

    private static final long serialVersionUID = 1L;

    public Keyboard() {
        setMacroURI("/WEB-INF/macros/keyboard.zul");
    }

    @Override
    public void afterCompose() {
        super.afterCompose();
        addForwardToAllButtons(this);

        // automatically attach focus listeners to all Textboxes in same Window
        Component win = findContainingWindow();
        if (win != null)
            addTextboxFocusListeners(win);
    }

    /** recursively forward all internal buttons' clicks to this.onButtonClick */
    private void addForwardToAllButtons(Component root) {
        for (Component c : root.getChildren()) {
            if (c instanceof Button btn)
                btn.addForward(Events.ON_CLICK, this, "onButtonClick");
            else if (!c.getChildren().isEmpty())
                addForwardToAllButtons(c);
        }
    }

    private Component findContainingWindow() {
        Component c = this;
        while (c != null && !(c instanceof Window))
            c = c.getParent();
        return c;
    }

    /** attach onFocus + onClick forwards from all Textboxes to this component */
    private void addTextboxFocusListeners(Component root) {
        for (Component c : root.getChildren()) {
            if (c instanceof Textbox tb) {
                if (tb.getId() == null || tb.getId().isEmpty()) {
                    System.err.println("Textbox without id cannot be tracked by Keyboard.");
                } else {
                    tb.addForward(Events.ON_FOCUS, this, "onTextboxFocus");
                    tb.addForward(Events.ON_CLICK, this, "onTextboxFocus");
                }
            }
            if (!c.getChildren().isEmpty())
                addTextboxFocusListeners(c);
        }
    }

    /** whenever any textbox gains focus or is clicked, update dynamic property */
    public void onTextboxFocus(ForwardEvent event) {
        Component origin = event.getOrigin().getTarget();
        if (origin instanceof Textbox tb) {
            String id = tb.getId();
            setDynamicProperty("targetId", id);
            tb.setAttribute("__keyboard_last_focused", Boolean.TRUE);
            clearOtherFocusMarkers(tb);
            System.out.println("[Keyboard] → switched target to: " + id);
        }
    }

    private void clearOtherFocusMarkers(Textbox active) {
        Component win = findContainingWindow();
        if (win == null)
            return;
        clearMarkersRecursive(win, active);
    }

    private void clearMarkersRecursive(Component root, Textbox active) {
        for (Component c : root.getChildren()) {
            if (c instanceof Textbox tb && tb != active)
                tb.removeAttribute("__keyboard_last_focused");
            if (!c.getChildren().isEmpty())
                clearMarkersRecursive(c, active);
        }
    }

    public void onButtonClick(ForwardEvent event) {
        Button button = (Button) event.getOrigin().getTarget();
        String value = button.getLabel();

        String targetId = (String) getDynamicProperty("targetId");

        // fallback: find textbox that last had focus
        if (targetId == null || targetId.isEmpty()) {
            Textbox tb = findLastFocusedTextbox();
            if (tb != null)
                targetId = tb.getId();
        }

        if (targetId == null || targetId.isEmpty()) {
            System.err.println("Keyboard: no active target; focus a textbox first.");
            return;
        }

        Component win = findContainingWindow();
        if (win == null)
            return;

        Component target = win.getFellowIfAny(targetId);
        if (!(target instanceof Textbox textbox)) {
            System.err.println("Keyboard: target '" + targetId + "' not found or not a Textbox");
            return;
        }

        if ("⌫".equals(value)) {
            String cur = textbox.getValue();
            if (cur != null && cur.length() > 0)
                textbox.setValue(cur.substring(0, cur.length() - 1));
        } else {
            String cur = textbox.getValue() != null ? textbox.getValue() : "";
            textbox.setValue(cur + value);
        }

        Events.postEvent(new Event("onKeyboardInput", textbox, value));
    }

    private Textbox findLastFocusedTextbox() {
        Component win = findContainingWindow();
        if (win == null)
            return null;
        return findMarkedTextbox(win);
    }

    private Textbox findMarkedTextbox(Component root) {
        for (Component c : root.getChildren()) {
            if (c instanceof Textbox tb) {
                if (Boolean.TRUE.equals(tb.getAttribute("__keyboard_last_focused")))
                    return tb;
            }
            if (!c.getChildren().isEmpty()) {
                Textbox res = findMarkedTextbox(c);
                if (res != null)
                    return res;
            }
        }
        return null;
    }
}
