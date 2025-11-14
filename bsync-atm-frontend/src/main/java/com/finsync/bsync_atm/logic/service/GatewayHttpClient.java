package com.finsync.bsync_atm.logic.service;

import com.finsync.bsync_atm.logic.config.AtmConfig;
import com.finsync.bsync_atm.logic.dto.AuthInitDto.AuthInitRequest;
import com.finsync.bsync_atm.logic.dto.AuthInitDto.AuthInitResponse;
import com.finsync.bsync_atm.logic.dto.ErrorResponse;
import com.finsync.bsync_atm.logic.dto.PinVerificationDto.PinVerificationRequest;
import com.finsync.bsync_atm.logic.dto.PinVerificationDto.PinVerificationResponse;
import com.finsync.bsync_atm.logic.dto.SessionEndDto.SessionEndRequest;
import com.finsync.bsync_atm.logic.dto.SessionEndDto.SessionEndResponse;
import com.finsync.bsync_atm.logic.exception.AuthenticationException;
import com.finsync.bsync_atm.logic.exception.NetworkException;
import com.google.gson.Gson;
import com.google.gson.GsonBuilder;

import java.io.IOException;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.time.Duration;

/**
 * HTTP Client for Gateway API communication.
 * Handles all REST API calls to the backend gateway service.
 */
public class GatewayHttpClient {
    
    private static GatewayHttpClient instance;
    
    private final HttpClient httpClient;
    private final Gson gson;
    private final AtmConfig config;
    
    private GatewayHttpClient() {
        this.config = AtmConfig.getInstance();
        this.httpClient = HttpClient.newBuilder()
            .connectTimeout(Duration.ofSeconds(config.getApiTimeout()))
            .build();
        this.gson = new GsonBuilder()
            .setPrettyPrinting()
            .create();
    }
    
    public static synchronized GatewayHttpClient getInstance() {
        if (instance == null) {
            instance = new GatewayHttpClient();
        }
        return instance;
    }
    
    /**
     * Step 1: Initialize authentication - validate card details
     * POST /atm/auth/init
     */
    public AuthInitResponse initAuth(AuthInitRequest request) throws NetworkException, AuthenticationException {
        String endpoint = config.getAuthInitEndpoint();
        
        try {
            String requestBody = gson.toJson(request);
            
            HttpRequest httpRequest = HttpRequest.newBuilder()
                .uri(URI.create(endpoint))
                .header("Content-Type", "application/json")
                .header("X-ATM-Cert-Serial", config.getCertSerial())
                .POST(HttpRequest.BodyPublishers.ofString(requestBody))
                .timeout(Duration.ofSeconds(config.getApiTimeout()))
                .build();
            
            HttpResponse<String> response = httpClient.send(httpRequest, HttpResponse.BodyHandlers.ofString());
            
            if (response.statusCode() == 200) {
                return gson.fromJson(response.body(), AuthInitResponse.class);
            } else {
                ErrorResponse error = gson.fromJson(response.body(), ErrorResponse.class);
                throw new AuthenticationException(error.message());
            }
            
        } catch (IOException e) {
            throw new NetworkException("Network error during authentication: " + e.getMessage(), e);
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            throw new NetworkException("Request interrupted", e);
        }
    }
    
    /**
     * Step 2: Verify PIN and create session
     * POST /atm/auth/pin
     */
    public PinVerificationResponse verifyPin(PinVerificationRequest request) throws NetworkException, AuthenticationException {
        String endpoint = config.getPinVerifyEndpoint();
        
        try {
            String requestBody = gson.toJson(request);
            
            HttpRequest httpRequest = HttpRequest.newBuilder()
                .uri(URI.create(endpoint))
                .header("Content-Type", "application/json")
                .header("X-ATM-Cert-Serial", config.getCertSerial())
                .POST(HttpRequest.BodyPublishers.ofString(requestBody))
                .timeout(Duration.ofSeconds(config.getApiTimeout()))
                .build();
            
            HttpResponse<String> response = httpClient.send(httpRequest, HttpResponse.BodyHandlers.ofString());
            
            if (response.statusCode() == 200) {
                return gson.fromJson(response.body(), PinVerificationResponse.class);
            } else {
                ErrorResponse error = gson.fromJson(response.body(), ErrorResponse.class);
                throw new AuthenticationException(error.message());
            }
            
        } catch (IOException e) {
            throw new NetworkException("Network error during PIN verification: " + e.getMessage(), e);
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            throw new NetworkException("Request interrupted", e);
        }
    }
    
    /**
     * End ATM session
     * POST /atm/auth/session/end
     */
    public SessionEndResponse endSession(SessionEndRequest request) throws NetworkException {
        String endpoint = config.getSessionEndEndpoint();
        
        try {
            String requestBody = gson.toJson(request);
            
            HttpRequest httpRequest = HttpRequest.newBuilder()
                .uri(URI.create(endpoint))
                .header("Content-Type", "application/json")
                .POST(HttpRequest.BodyPublishers.ofString(requestBody))
                .timeout(Duration.ofSeconds(config.getApiTimeout()))
                .build();
            
            HttpResponse<String> response = httpClient.send(httpRequest, HttpResponse.BodyHandlers.ofString());
            
            if (response.statusCode() == 200) {
                return gson.fromJson(response.body(), SessionEndResponse.class);
            } else {
                ErrorResponse error = gson.fromJson(response.body(), ErrorResponse.class);
                throw new NetworkException("Session end failed: " + error.message());
            }
            
        } catch (IOException e) {
            throw new NetworkException("Network error during session end: " + e.getMessage(), e);
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            throw new NetworkException("Request interrupted", e);
        }
    }
}
