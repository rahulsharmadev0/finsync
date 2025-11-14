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

import java.util.Locale;
import java.util.Set;

public class Header extends HtmlMacroComponent {

    private static final long serialVersionUID = 7685161039492926787L;

    @Wire
    private Combobox languageCombo;

    public Header() {
        setMacroURI("/WEB-INF/macros/header.zul");
    }

    @Override
    public void afterCompose() {
        super.afterCompose();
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
