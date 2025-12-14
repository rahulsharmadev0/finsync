package com.finsync.bsync_atm.ui.util;

import org.zkoss.zk.ui.Component;
import org.zkoss.zk.ui.Executions;
import org.zkoss.zk.ui.event.Event;
import org.zkoss.zk.ui.event.EventListener;
import org.zkoss.zk.ui.event.Events;
import org.zkoss.zul.Button;
import org.zkoss.zul.Label;
import org.zkoss.zul.Window;
import org.zkoss.zk.ui.Page;

import java.util.HashMap;
import java.util.Map;

/**
 * Custom ATM-themed message box that matches the application design.
 * Provides a consistent UI for error, information, success, and confirmation
 * messages.
 */
public class AtmMessageBox {

    // Message types
    public static final String ERROR = "error";
    public static final String SUCCESS = "success";
    public static final String INFO = "info";
    public static final String WARNING = "warning";
    public static final String QUESTION = "question";

    // Button types
    public static final int OK = 1;
    public static final int YES_NO = 2;
    public static final int YES_NO_CANCEL = 3;

    // Event names
    public static final String ON_OK = "onOK";
    public static final String ON_YES = "onYES";
    public static final String ON_NO = "onNO";
    public static final String ON_CANCEL = "onCANCEL";

    /**
     * Show a simple message box with OK button
     */
    public static void show(String message, String title, String type) {
        show(message, title, OK, type, null);
    }

    /**
     * Show a message box with callback
     */
    public static void show(String message, String title, int buttons, String type, EventListener<Event> callback) {
        Map<String, Object> params = new HashMap<>();
        params.put("message", message);
        params.put("title", title);
        params.put("type", type);
        params.put("buttons", buttons);
        params.put("callback", callback);

        // Ensure only one message box exists at a time (Singleton UI pattern)
        // This prevents "Not unique in ID space" errors when multiple messages are
        // triggered sequentially
        Page page = Executions.getCurrent().getDesktop().getFirstPage();
        if (page != null) {
            Component existingMsg = page.getFellowIfAny("msgWindow");
            if (existingMsg != null) {
                existingMsg.detach();
            }
        }

        Window window = (Window) Executions.createComponents(
                "/WEB-INF/zul/atm-messagebox.zul", null, params);
        window.doModal();
    }

    /**
     * Show error message
     */
    public static void showError(String message, String title) {
        show(message, title, ERROR);
    }

    /**
     * Show success message
     */
    public static void showSuccess(String message, String title) {
        show(message, title, SUCCESS);
    }

    /**
     * Show info message
     */
    public static void showInfo(String message, String title) {
        show(message, title, INFO);
    }

    /**
     * Show warning message
     */
    public static void showWarning(String message, String title) {
        show(message, title, WARNING);
    }

    /**
     * Show confirmation dialog with Yes/No buttons
     */
    public static void showConfirm(String message, String title, EventListener<Event> callback) {
        show(message, title, YES_NO, QUESTION, callback);
    }

    /**
     * Show question dialog with Yes/No/Cancel buttons
     */
    public static void showQuestion(String message, String title, EventListener<Event> callback) {
        show(message, title, YES_NO_CANCEL, QUESTION, callback);
    }

    /**
     * Get icon class based on message type
     */
    public static String getIconClass(String type) {
        switch (type) {
            case ERROR:
                return "z-icon-times-circle";
            case SUCCESS:
                return "z-icon-check-circle";
            case WARNING:
                return "z-icon-exclamation-triangle";
            case INFO:
                return "z-icon-info-circle";
            case QUESTION:
                return "z-icon-question-circle";
            default:
                return "z-icon-info-circle";
        }
    }

    /**
     * Get color based on message type
     */
    public static String getColor(String type) {
        switch (type) {
            case ERROR:
                return "#f44336"; // Red
            case SUCCESS:
                return "#51B256"; // Green (matching verifyBtn)
            case WARNING:
                return "#ff9800"; // Orange
            case INFO:
                return "#2196F3"; // Blue
            case QUESTION:
                return "#14306d"; // Navy (matching theme)
            default:
                return "#2196F3";
        }
    }

    /**
     * Get background gradient based on message type
     */
    public static String getBackgroundGradient(String type) {
        switch (type) {
            case ERROR:
                return "linear-gradient(135deg, #7a1515 0%, #4d0e0e 100%)";
            case SUCCESS:
                return "linear-gradient(135deg, #2e6b32 0%, #1d4420 100%)";
            case WARNING:
                return "linear-gradient(135deg, #9d5e00 0%, #6b4000 100%)";
            case INFO:
                return "linear-gradient(135deg, #14306d 0%, #0d2a67 100%)";
            case QUESTION:
                return "linear-gradient(135deg, #14306d 0%, #0b2a7a 100%)";
            default:
                return "linear-gradient(135deg, #14306d 0%, #0d2a67 100%)";
        }
    }
}
