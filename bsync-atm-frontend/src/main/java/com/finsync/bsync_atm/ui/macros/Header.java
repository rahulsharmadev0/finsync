package com.finsync.bsync_atm.ui.macros;

import org.zkoss.util.Locales;
import org.zkoss.web.Attributes;
import org.zkoss.zk.ui.Executions;
import org.zkoss.zk.ui.Sessions;
import org.zkoss.zk.ui.HtmlMacroComponent;
import org.zkoss.zk.ui.select.annotation.Listen;
import org.zkoss.zk.ui.select.annotation.Wire;
import org.zkoss.zul.Combobox;
import org.zkoss.zul.Comboitem;
import org.zkoss.zul.Label;
import org.zkoss.zul.Timer;

import java.time.LocalTime;
import java.time.format.DateTimeFormatter;
import java.util.Locale;
import java.util.Set;

public class Header extends HtmlMacroComponent {

    private static final long serialVersionUID = 7685161039492926787L;

    @Wire
    private Combobox languageCombo;


    @Wire
    private Label timeLabel;

    @Wire
    private Timer clockTimer;
    
    private static final DateTimeFormatter TIME_FORMATTER = DateTimeFormatter.ofPattern("HH:mm:ss");

    @Listen("onTimer = #clockTimer")
    public void onClockTimer() {
        timeLabel.setValue(LocalTime.now().format(TIME_FORMATTER));
    }


    public Header() {
        setMacroURI("/WEB-INF/macros/header.zul");
    }

    @Override
    public void afterCompose() {
        super.afterCompose();
        // Initialize time display
        timeLabel.setValue(LocalTime.now().format(TIME_FORMATTER));
        // Start the timer
        if (clockTimer != null) {
            clockTimer.start();
        }
        // select default based on current locale
        Locale current = Locales.getCurrent();
        String lang = current.getLanguage();
        for (Comboitem item : languageCombo.getItems()) {
            if (lang.equals(item.getValue())) {
                languageCombo.setSelectedItem(item);
                break;
            }
        }
    }

    @Listen("onSelect = #languageCombo")
    public void changeLang(org.zkoss.zk.ui.event.SelectEvent<Comboitem, Comboitem> event) {
        Set<Comboitem> items = event.getSelectedItems();
        if (items == null || items.isEmpty()) {
            return;
        }
        Comboitem selected = items.iterator().next();
        String code = selected.getValue();

        Locale locale = Locale.forLanguageTag(code);
        // save to session
        Sessions.getCurrent().setAttribute(Attributes.PREFERRED_LOCALE, locale);
        // set thread local
        Locales.setThreadLocal(locale);
        // reload
        Executions.sendRedirect(null);
    }

}
