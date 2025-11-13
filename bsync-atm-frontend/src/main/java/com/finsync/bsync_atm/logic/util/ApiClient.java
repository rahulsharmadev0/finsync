package com.finsync.bsync_atm.logic.util;

import java.util.logging.Level;
import java.util.logging.Logger;

import com.finsync.bsync_atm.logic.config.AtmConfig;
import com.finsync.bsync_atm.logic.dto.ErrorResponse;
import com.finsync.bsync_atm.logic.exception.AuthenticationException;
import com.finsync.bsync_atm.logic.exception.NetworkException;

/**
 * Centralised API client responsible for JSON serialisation, error parsing,
 * timeout handling, and logging.
 */
public class ApiClient {

    private static final Logger LOGGER = Logger.getLogger(ApiClient.class.getName());

    private final AtmConfig config;

    public ApiClient() {
        this(AtmConfig.getInstance());
    }

    public ApiClient(AtmConfig config) {
        this.config = config;
    }

    /**
     * Execute a POST request and parse the JSON response into the provided type.
     * Authentication error payloads are converted to {@link AuthenticationException}.
     */
    public <RequestT, ResponseT> ResponseT post(
            String endpoint,
            RequestT request,
            Class<ResponseT> responseType) throws AuthenticationException, NetworkException {
        return post(endpoint, request, responseType, true);
    }

    /**
     * Execute a POST request with optional error payload parsing.
     */
    public <RequestT, ResponseT> ResponseT post(
            String endpoint,
            RequestT request,
            Class<ResponseT> responseType,
            boolean detectErrorPayload) throws AuthenticationException, NetworkException {

        String serializedRequest = JsonUtil.toJson(request);
        log(Level.INFO, () -> buildLogMessage("Request", endpoint, serializedRequest));

        try {
            String responseJson = HttpClient.post(
                    endpoint,
                    serializedRequest,
                    config.getCertSerial(),
                    config.getApiTimeout());

            log(Level.INFO, () -> buildLogMessage("Response", endpoint, responseJson));

            if (detectErrorPayload && isErrorPayload(responseJson)) {
                ErrorResponse error = JsonUtil.fromJson(responseJson, ErrorResponse.class);
                String message = error != null && error.message() != null
                        ? error.message()
                        : "Authentication failed";
                throw new AuthenticationException(message);
            }

            return JsonUtil.fromJson(responseJson, responseType);
        } catch (AuthenticationException | NetworkException e) {
            throw e;
        } catch (Exception e) {
            throw new NetworkException("Failed to process API response: " + e.getMessage(), e);
        }
    }

    private boolean isErrorPayload(String responseJson) {
        try {
            ErrorResponse error = JsonUtil.fromJson(responseJson, ErrorResponse.class);
            return error != null && (error.error() != null || error.message() != null);
        } catch (Exception ex) {
            log(Level.FINE, () -> "Unable to parse response as error payload: " + ex.getMessage());
            return false;
        }
    }

    private void log(Level level, java.util.function.Supplier<String> messageSupplier) {
        if (LOGGER.isLoggable(level)) {
            LOGGER.log(level, messageSupplier);
        }
    }

    private String buildLogMessage(String stage, String endpoint, String payload) {
        return new StringBuilder()
                .append(stage)
                .append(" -> ")
                .append(endpoint)
                .append('\n')
                .append(payload)
                .toString();
    }
}
