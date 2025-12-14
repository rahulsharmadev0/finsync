package com.finsync.bsync_atm.ui.pages;

import org.zkoss.zk.ui.Component;
import org.zkoss.zk.ui.Executions;
import org.zkoss.zk.ui.Sessions;
import org.zkoss.zk.ui.event.Event;
import org.zkoss.zk.ui.select.SelectorComposer;
import org.zkoss.zk.ui.select.annotation.Listen;
import org.zkoss.zk.ui.select.annotation.Wire;

import java.util.Locale;
import java.util.Map;
import java.util.logging.Logger;

/**
 * Composer for the language selection screen.
 * This is the first screen users see when accessing the ATM.
 * Supports English, Hindi, Telugu, Tamil, Gujarati, and Kannada.
 */
public class SelectLanguageComposer extends SelectorComposer<Component> {

    private static final long serialVersionUID = 1L;
    private static final Logger log = Logger.getLogger(SelectLanguageComposer.class.getName());

    @Wire
    private Component footerComp;

    @Override
    public void doAfterCompose(Component comp) throws Exception {
        super.doAfterCompose(comp);

        // Hide exit button in footer (not needed for language selection)
        if (footerComp != null) {
            Component exitBtn = footerComp.getFellowIfAny("exitBtn");
            if (exitBtn != null) {
                exitBtn.setVisible(false);
            }
        }
    }

    private static final Map<String, String[]> LANGUAGE_MAP = Map.of(
            "btnEnglish", new String[] { "en", "English" },
            "btnHindi", new String[] { "hi", "हिन्दी" },
            "btnTelugu", new String[] { "te", "తెలుగు" },
            "btnTamil", new String[] { "ta", "தமிழ்" },
            "btnGujarati", new String[] { "gu", "ગુજરાતી" },
            "btnKannada", new String[] { "kn", "ಕನ್ನಡ" });

    @Listen("onClick = #btnEnglish, #btnHindi, #btnTelugu, #btnTamil, #btnGujarati, #btnKannada")
    public void onSelectLanguage(Event event) {
        String buttonId = event.getTarget().getId();
        String[] langInfo = LANGUAGE_MAP.getOrDefault(buttonId, LANGUAGE_MAP.get("btnEnglish"));
        setLanguage(langInfo[0], langInfo[1]);
        redirectToLogin();
    }

    /**
     * Set the selected language in the session
     * 
     * @param language     Language code (en, hi, te, ta, gu, kn)
     * @param languageName Display name of the language
     */
    private void setLanguage(String language, String languageName) {
        // Set locale in session
        Locale locale = new Locale(language);
        Sessions.getCurrent().setAttribute("locale", locale);

        // Update preferred locale for ZK
        Sessions.getCurrent().setAttribute(org.zkoss.web.Attributes.PREFERRED_LOCALE, locale);

        log.info("Language selected: " + languageName + " (" + language + ")");
    }

    /**
     * Redirect to virtual card login page
     */
    private void redirectToLogin() {
        Executions.sendRedirect("virtual-card-login.zul");
    }
}
