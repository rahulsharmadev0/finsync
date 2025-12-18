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

        // Scan all parent windows/IdSpaces for textboxes to track focus
        // This ensures usability even if Keyboard is in a popup window
        scanAncestorsForTextboxes(this);
    }

    private void scanAncestorsForTextboxes(Component comp) {
        Component current = comp;
        while (current != null) {
            if (current instanceof Window) {
                addTextboxFocusListeners(current);
            }
            current = current.getParent();
        }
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

    // Helper to find parent window (legacy support, though scanAncestors covers it)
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
                if (tb.getId() != null && !tb.getId().isEmpty()) {
                    // Avoid double-adding if already added (ZK handles this gracefully usually, but
                    // good to be safe)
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
            // Clear markers globally
            clearMarkersGlobal(tb);
            System.out.println("[Keyboard] → switched target to: " + id);
        }
    }

    private void clearMarkersGlobal(Textbox active) {
        // Walk up to root and clear down
        Component root = active;
        while (root.getParent() != null)
            root = root.getParent();
        clearMarkersRecursive(root, active);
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

        // fallback: find textbox that last had focus globally
        if (targetId == null || targetId.isEmpty()) {
            Textbox tb = findLastFocusedTextboxGlobal();
            if (tb != null) {
                targetId = tb.getId();
                // Update component ref if we found it via marker
                // But we need the ID to look it up in context, or just use the reference `tb`
                // Let's use `tb` directly if we found it via fallback
                updateTextboxContent(tb, value);
                return;
            }
        }

        if (targetId == null || targetId.isEmpty()) {
            System.err.println("Keyboard: no active target; focus a textbox first.");
            return;
        }

        // Find target by ID walking up scopes
        Component target = findTargetById(targetId);

        if (!(target instanceof Textbox textbox)) {
            System.err.println("Keyboard: target '" + targetId + "' not found or not a Textbox");
            return;
        }

        updateTextboxContent(textbox, value);
    }

    private void updateTextboxContent(Textbox textbox, String value) {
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

    private Component findTargetById(String id) {
        Component current = this;
        while (current != null) {
            if (current instanceof IdSpace) {
                Component found = current.getFellowIfAny(id);
                if (found != null)
                    return found;
            }
            current = current.getParent();
        }
        return null;
    }

    private Textbox findLastFocusedTextboxGlobal() {
        // Walk up to root
        Component root = this;
        while (root.getParent() != null)
            root = root.getParent();
        return findMarkedTextbox(root);
    }

    // findMarkedTextbox is reused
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
