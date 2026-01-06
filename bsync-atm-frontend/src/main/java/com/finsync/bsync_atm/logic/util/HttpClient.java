package com.finsync.bsync_atm.logic.util;

import java.io.*;
import java.net.HttpURLConnection;
import java.net.URI;
import java.net.URL;
import java.nio.charset.StandardCharsets;

import com.finsync.bsync_atm.logic.exception.NetworkException;

/**
 * HTTP Client utility for making API calls.
 * Follows Single Responsibility Principle - handles only HTTP communication.
 */
public class HttpClient {

    private static final int DEFAULT_TIMEOUT_MILLIS = 30000; // 30 seconds

    /**
     * Make a POST request with JSON body using the default timeout.
     *
     * @param url Target URL
     * @param jsonBody JSON request body
     * @param certSerial Certificate serial for X-ATM-Cert-Serial header
     * @return Response body as string
     * @throws NetworkException if request fails
     */
    public static String post(String url, String jsonBody, String certSerial) throws NetworkException {
        return executePost(url, jsonBody, certSerial, DEFAULT_TIMEOUT_MILLIS);
    }

    /**
     * Make a POST request with JSON body and a custom timeout.
     *
     * @param url Target URL
     * @param jsonBody JSON request body
     * @param certSerial Certificate serial for X-ATM-Cert-Serial header
     * @param timeoutSeconds Timeout in seconds; non-positive values fallback to default
     * @return Response body as string
     * @throws NetworkException if request fails
     */
    public static String post(String url, String jsonBody, String certSerial, int timeoutSeconds) throws NetworkException {
        int timeoutMillis = timeoutSeconds > 0 ? timeoutSeconds * 1000 : DEFAULT_TIMEOUT_MILLIS;
        return executePost(url, jsonBody, certSerial, timeoutMillis);
    }

    private static String executePost(String url, String jsonBody, String certSerial, int timeoutMillis) throws NetworkException {
        HttpURLConnection connection = null;

        try {
            URL apiUrl = URI.create(url).toURL();
            connection = (HttpURLConnection) apiUrl.openConnection();
            connection.setRequestMethod("POST");
            connection.setRequestProperty("Content-Type", "application/json");
            connection.setRequestProperty("Accept", "application/json");

            if (certSerial != null && !certSerial.isEmpty()) {
                connection.setRequestProperty("X-ATM-Cert-Serial", certSerial);
            }

            connection.setDoOutput(true);
            connection.setConnectTimeout(timeoutMillis);
            connection.setReadTimeout(timeoutMillis);

            // Write request body
            try (OutputStream os = connection.getOutputStream()) {
                byte[] input = jsonBody.getBytes(StandardCharsets.UTF_8);
                os.write(input, 0, input.length);
            }

            // Read response
            int responseCode = connection.getResponseCode();

            if (responseCode >= 200 && responseCode < 300) {
                return readResponse(connection.getInputStream());
            } else {
                String errorBody = readResponse(connection.getErrorStream());
                throw new NetworkException("HTTP " + responseCode + ": " + errorBody);
            }

        } catch (IllegalArgumentException e) {
            throw new NetworkException("Invalid URL: " + url, e);
        } catch (IOException e) {
            throw new NetworkException("Network request failed: " + e.getMessage(), e);
        } finally {
            if (connection != null) {
                connection.disconnect();
            }
        }
    }
    
    /**
     * Read response from input stream
     */
    private static String readResponse(InputStream inputStream) throws IOException {
        if (inputStream == null) {
            return "";
        }
        
        try (BufferedReader br = new BufferedReader(
                new InputStreamReader(inputStream, StandardCharsets.UTF_8))) {
            StringBuilder response = new StringBuilder();
            String line;
            
            while ((line = br.readLine()) != null) {
                response.append(line);
            }
            
            return response.toString();
        }
    }
}
