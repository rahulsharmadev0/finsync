package logic.service;

import logic.config.AtmConfig;
import logic.dto.AuthInitDto.*;
import logic.dto.PinVerificationDto.*;
import logic.dto.SessionEndDto.*;
import logic.exception.AuthenticationException;
import logic.exception.NetworkException;
import logic.exception.ValidationException;
import logic.repository.AtmAuthRepository;
import logic.util.ValidationUtil;

/**
 * Service layer for ATM Authentication operations.
 * Follows Single Responsibility Principle - handles business logic.
 * Acts as a facade between UI and repository layer.
 */
public class AtmAuthService {
    
    private final AtmAuthRepository repository;
    private final AtmConfig config;
    
    // Singleton instance
    private static AtmAuthService instance;
    
    private AtmAuthService() {
        this.repository = new AtmAuthRepository();
        this.config = AtmConfig.getInstance();
    }
    
    /**
     * Get singleton instance
     */
    public static synchronized AtmAuthService getInstance() {
        if (instance == null) {
            instance = new AtmAuthService();
        }
        return instance;
    }
    
    /**
     * Validate card and initialize authentication
     * 
     * @param cardNumber Card number (16 digits)
     * @param expiry Expiry date (MM/YYYY)
     * @param cvv CVV (3-4 digits)
     * @return Card holder and account information
     * @throws ValidationException if input validation fails
     * @throws AuthenticationException if authentication fails
     * @throws NetworkException if network error occurs
     */
    public AuthInitResponse validateCard(String cardNumber, String expiry, String cvv) 
            throws ValidationException, AuthenticationException, NetworkException {
        
        // Step 1: Validate inputs
        ValidationUtil.validateCardNumber(cardNumber);
        ValidationUtil.validateExpiry(expiry);
        ValidationUtil.validateCvv(cvv);
        
        // Step 2: Clean inputs (remove formatting)
        String cleanCardNumber = cardNumber.replaceAll("[\\s-]", "");
        String cleanExpiry = expiry.replaceAll("/", "");
        
        // Step 3: Build request
        AuthInitRequest request = new AuthInitRequest(
            config.getAtmId(),
            cleanCardNumber,
            cleanExpiry,
            cvv
        );
        
        // Step 4: Call API
        return repository.initAuth(request);
    }
    
    /**
     * Verify PIN and create session
     * 
     * @param cardNumber Card number
     * @param pin PIN (4-6 digits)
     * @return Session token and account information
     * @throws ValidationException if input validation fails
     * @throws AuthenticationException if PIN verification fails
     * @throws NetworkException if network error occurs
     */
    public PinVerificationResponse verifyPin(String cardNumber, String pin) 
            throws ValidationException, AuthenticationException, NetworkException {
        
        // Step 1: Validate inputs
        ValidationUtil.validateCardNumber(cardNumber);
        ValidationUtil.validatePin(pin);
        
        // Step 2: Clean inputs
        String cleanCardNumber = cardNumber.replaceAll("[\\s-]", "");
        
        // Step 3: Build request
        PinVerificationRequest request = new PinVerificationRequest(
            config.getAtmId(),
            cleanCardNumber,
            pin
        );
        
        // Step 4: Call API
        return repository.verifyPin(request);
    }
    
    /**
     * End ATM session
     * 
     * @param sessionToken Session token to end
     * @return Session end response
     * @throws NetworkException if network error occurs
     */
    public SessionEndResponse endSession(String sessionToken) throws NetworkException {
        
        if (sessionToken == null || sessionToken.isEmpty()) {
            throw new IllegalArgumentException("Session token is required");
        }
        
        SessionEndRequest request = new SessionEndRequest(
            sessionToken,
            config.getAtmId()
        );
        
        return repository.endSession(request);
    }
}
