package com.finsync.bsync_atm.logic.repository;

import com.finsync.bsync_atm.logic.config.AtmConfig;
import com.finsync.bsync_atm.logic.dto.AuthInitDto.*;
import com.finsync.bsync_atm.logic.dto.PinVerificationDto.*;
import com.finsync.bsync_atm.logic.dto.SessionEndDto.*;
import com.finsync.bsync_atm.logic.exception.AuthenticationException;
import com.finsync.bsync_atm.logic.exception.NetworkException;
import com.finsync.bsync_atm.logic.util.ApiClient;

/**
 * Repository for ATM Authentication API calls.
 * Follows Repository Pattern - handles all API communication.
 * Implements Interface Segregation Principle.
 */
public class AtmAuthRepository {
    
    private final AtmConfig config;
    private final ApiClient apiClient;
    
    public AtmAuthRepository() {
        this(AtmConfig.getInstance(), new ApiClient());
    }

    public AtmAuthRepository(AtmConfig config, ApiClient apiClient) {
        this.config = config;
        this.apiClient = apiClient;
    }
    
    /**
     * Initialize authentication - validate card details
     * 
     * @param request Card validation request
     * @return Card and account information
     * @throws AuthenticationException if authentication fails
     * @throws NetworkException if network error occurs
     */
    public AuthInitResponse initAuth(AuthInitRequest request) 
            throws AuthenticationException, NetworkException {
        
        String endpoint = config.getAuthInitEndpoint();
        return apiClient.post(endpoint, request, AuthInitResponse.class);
    }
    
    /**
     * Verify PIN and create session
     * 
     * @param request PIN verification request
     * @return Session token and account details
     * @throws AuthenticationException if PIN verification fails
     * @throws NetworkException if network error occurs
     */
    public PinVerificationResponse verifyPin(PinVerificationRequest request) 
            throws AuthenticationException, NetworkException {
        
        String endpoint = config.getPinVerifyEndpoint();
        return apiClient.post(endpoint, request, PinVerificationResponse.class);
    }
    
    /**
     * End ATM session
     * 
     * @param request Session end request
     * @return Session end response
     * @throws NetworkException if network error occurs
     */
    public SessionEndResponse endSession(SessionEndRequest request) throws NetworkException {
        
        String endpoint = config.getSessionEndEndpoint();
        try {
            return apiClient.post(endpoint, request, SessionEndResponse.class, false);
        } catch (AuthenticationException e) {
            throw new NetworkException("Failed to end session: " + e.getMessage(), e);
        }
    }
}
