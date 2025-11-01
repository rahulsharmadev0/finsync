package logic.service;

import org.zkoss.zk.ui.Session;
import org.zkoss.zk.ui.Sessions;

import logic.dto.AuthInitDto.AuthInitResponse;
import logic.dto.PinVerificationDto.PinVerificationResponse;

/**
 * Session manager backed by the current ZK {@link Session} so each browser
 * session receives isolated state while the application avoids static mutable
 * fields. See the ZK authentication guides for recommended session-scoped
 * patterns.
 */
public class SessionManager {

    private static final String ATTR_PREFIX = SessionManager.class.getName() + ".";
    private static final String ATTR_SESSION_TOKEN = ATTR_PREFIX + "SESSION_TOKEN";
    private static final String ATTR_ACCOUNT_ID = ATTR_PREFIX + "ACCOUNT_ID";
    private static final String ATTR_CARD_HOLDER = ATTR_PREFIX + "CARD_HOLDER";
    private static final String ATTR_CARD_NUMBER = ATTR_PREFIX + "CARD_NUMBER";
    private static final String ATTR_ACCOUNT_NUMBER = ATTR_PREFIX + "ACCOUNT_NUMBER";
    private static final String ATTR_ACCOUNT_TYPE = ATTR_PREFIX + "ACCOUNT_TYPE";
    private static final String ATTR_SESSION_EXPIRES = ATTR_PREFIX + "SESSION_EXPIRES";
    private static final String ATTR_CARD_INFO = ATTR_PREFIX + "CARD_INFO";

    private static SessionManager instance;

    private SessionManager() {
        // Prevent external instantiation
    }

    public static synchronized SessionManager getInstance() {
        if (instance == null) {
            instance = new SessionManager();
        }
        return instance;
    }

    /**
     * Store card information after successful card validation.
     */
    public void storeCardInfo(AuthInitResponse cardInfo, String cardNumber) {
        Session session = requireSession();
        session.setAttribute(ATTR_CARD_INFO, cardInfo);
        session.setAttribute(ATTR_CARD_NUMBER, cardNumber);
        session.setAttribute(ATTR_CARD_HOLDER, cardInfo.getCardHolderName());
        session.setAttribute(ATTR_ACCOUNT_NUMBER, cardInfo.getAccountNumber());
        session.setAttribute(ATTR_ACCOUNT_TYPE, cardInfo.getAccountType());
    }

    /**
     * Create session after successful PIN verification.
     */
    public void createSession(PinVerificationResponse response) {
        Session session = requireSession();
        session.setAttribute(ATTR_SESSION_TOKEN, response.getSessionToken());
        session.setAttribute(ATTR_ACCOUNT_ID, response.getAccountId());
        session.setAttribute(ATTR_CARD_HOLDER, response.getCardHolderName());
        session.setAttribute(ATTR_SESSION_EXPIRES, response.getExpiresAt());
    }

    /**
     * Clear all per-user session data.
     */
    public void clearSession() {
        Session session = Sessions.getCurrent();
        if (session == null) {
            return;
        }

        session.removeAttribute(ATTR_SESSION_TOKEN);
        session.removeAttribute(ATTR_ACCOUNT_ID);
        session.removeAttribute(ATTR_CARD_HOLDER);
        session.removeAttribute(ATTR_CARD_NUMBER);
        session.removeAttribute(ATTR_ACCOUNT_NUMBER);
        session.removeAttribute(ATTR_ACCOUNT_TYPE);
        session.removeAttribute(ATTR_SESSION_EXPIRES);
        session.removeAttribute(ATTR_CARD_INFO);
    }

    /**
     * Check if user has an active authenticated session.
     */
    public boolean hasActiveSession() {
        Session session = Sessions.getCurrent();
        if (session == null) {
            return false;
        }

        String token = getAttribute(session, ATTR_SESSION_TOKEN, String.class);
        Long expiresAt = getAttribute(session, ATTR_SESSION_EXPIRES, Long.class);

        return token != null && expiresAt != null && System.currentTimeMillis() < expiresAt;
    }

    /**
     * Check if card information is stored for the current session.
     */
    public boolean hasCardInfo() {
        Session session = Sessions.getCurrent();
        if (session == null) {
            return false;
        }
        return session.getAttribute(ATTR_CARD_INFO) != null;
    }

    public String getSessionToken() {
        return getAttribute(ATTR_SESSION_TOKEN, String.class);
    }

    public String getAccountId() {
        return getAttribute(ATTR_ACCOUNT_ID, String.class);
    }

    public String getCardHolderName() {
        String holder = getAttribute(ATTR_CARD_HOLDER, String.class);
        if (holder != null) {
            return holder;
        }
        AuthInitResponse cardInfo = getCardInfo();
        return cardInfo != null ? cardInfo.getCardHolderName() : null;
    }

    public String getCardNumber() {
        return getAttribute(ATTR_CARD_NUMBER, String.class);
    }

    public String getAccountNumber() {
        return getAttribute(ATTR_ACCOUNT_NUMBER, String.class);
    }

    public String getAccountType() {
        return getAttribute(ATTR_ACCOUNT_TYPE, String.class);
    }

    public AuthInitResponse getCardInfo() {
        return getAttribute(ATTR_CARD_INFO, AuthInitResponse.class);
    }

    public long getSessionExpiresAt() {
        Long expires = getAttribute(ATTR_SESSION_EXPIRES, Long.class);
        return expires != null ? expires : 0L;
    }

    private Session requireSession() {
        Session session = Sessions.getCurrent();
        if (session == null) {
            throw new IllegalStateException("No active ZK session available for SessionManager");
        }
        return session;
    }

    private <T> T getAttribute(String key, Class<T> type) {
        Session session = Sessions.getCurrent();
        if (session == null) {
            return null;
        }
        return getAttribute(session, key, type);
    }

    private <T> T getAttribute(Session session, String key, Class<T> type) {
        Object value = session.getAttribute(key);
        if (type.isInstance(value)) {
            return type.cast(value);
        }
        if (value instanceof Number && type.equals(Long.class)) {
            return type.cast(((Number) value).longValue());
        }
        return null;
    }
}
