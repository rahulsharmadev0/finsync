package com.finsync.bsync_atm.logic.util;

import java.util.logging.Level;
import java.util.logging.Logger;

import com.finsync.bsync_atm.logic.config.AtmConfig;
import com.finsync.bsync_atm.logic.exception.AuthenticationException;
import com.finsync.bsync_atm.logic.exception.NetworkException;

/**
 * Legacy API client - kept for backward compatibility with non-ATM operations.
 * ATM operations now use GatewayGrpcClient instead.
 * @deprecated Use GatewayGrpcClient for ATM operations
 * 
 * Note: Must be injected with AtmConfig from Spring context.
 */
@Deprecated
public class ApiClient {

    private static final Logger LOGGER = Logger.getLogger(ApiClient.class.getName());

    private final AtmConfig config;

    /**
     * Constructor accepting AtmConfig - required for Spring bean injection.
     * @param config The ATM configuration bean
     */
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
                String message = extractErrorMessage(responseJson);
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
            return responseJson != null && 
                   (responseJson.contains("\"error\"") || responseJson.contains("\"message\""));
        } catch (Exception ex) {
            log(Level.FINE, () -> "Unable to parse response as error payload: " + ex.getMessage());
            return false;
        }
    }
    
    private String extractErrorMessage(String responseJson) {
        try {
            // Simple extraction of message field
            if (responseJson.contains("\"message\"")) {
                int start = responseJson.indexOf("\"message\":") + 10;
                int end = responseJson.indexOf("\"", start + 1);
                if (start > 0 && end > start) {
                    return responseJson.substring(start + 1, end);
                }
            }
            return "Authentication failed";
        } catch (Exception ex) {
            return "Authentication failed";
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
