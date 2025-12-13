package com.finsync.bankingsystem.integration.client;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.SerializationFeature;
import com.fasterxml.jackson.datatype.jsr310.JavaTimeModule;
import com.finsync.bankingsystem.integration.config.TestConfig;
import okhttp3.*;

import java.io.IOException;
import java.util.concurrent.TimeUnit;

/**
 * REST API client for Gateway integration tests.
 * Handles HTTP requests to Gateway REST endpoints.
 */
public class RestApiClient {

    private final OkHttpClient httpClient;
    private final ObjectMapper objectMapper;
    private final String baseUrl;
    private String accessToken;

    public RestApiClient() {
        this.baseUrl = TestConfig.GATEWAY_REST_BASE_URL;
        this.httpClient = new OkHttpClient.Builder()
                .connectTimeout(TestConfig.HTTP_TIMEOUT_SECONDS, TimeUnit.SECONDS)
                .readTimeout(TestConfig.HTTP_TIMEOUT_SECONDS, TimeUnit.SECONDS)
                .writeTimeout(TestConfig.HTTP_TIMEOUT_SECONDS, TimeUnit.SECONDS)
                .build();

        this.objectMapper = new ObjectMapper();
        this.objectMapper.registerModule(new JavaTimeModule());
        this.objectMapper.disable(SerializationFeature.WRITE_DATES_AS_TIMESTAMPS);
    }

    public void setAccessToken(String accessToken) {
        this.accessToken = accessToken;
    }

    /**
     * POST request with JSON body
     */
    public Response post(String endpoint, Object requestBody) throws IOException {
        String json = objectMapper.writeValueAsString(requestBody);

        RequestBody body = RequestBody.create(
                json,
                MediaType.parse(TestConfig.CONTENT_TYPE_JSON));

        Request.Builder requestBuilder = new Request.Builder()
                .url(baseUrl + TestConfig.API_PREFIX + endpoint)
                .post(body)
                .header(TestConfig.HEADER_CONTENT_TYPE, TestConfig.CONTENT_TYPE_JSON);

        if (accessToken != null) {
            requestBuilder.header(TestConfig.HEADER_AUTHORIZATION, "Bearer " + accessToken);
        }

        return httpClient.newCall(requestBuilder.build()).execute();
    }

    /**
     * GET request
     */
    public Response get(String endpoint) throws IOException {
        Request.Builder requestBuilder = new Request.Builder()
                .url(baseUrl + TestConfig.API_PREFIX + endpoint)
                .get()
                .header(TestConfig.HEADER_CONTENT_TYPE, TestConfig.CONTENT_TYPE_JSON);

        if (accessToken != null) {
            requestBuilder.header(TestConfig.HEADER_AUTHORIZATION, "Bearer " + accessToken);
        }

        return httpClient.newCall(requestBuilder.build()).execute();
    }

    /**
     * PUT request with JSON body
     */
    public Response put(String endpoint, Object requestBody) throws IOException {
        String json = objectMapper.writeValueAsString(requestBody);

        RequestBody body = RequestBody.create(
                json,
                MediaType.parse(TestConfig.CONTENT_TYPE_JSON));

        Request.Builder requestBuilder = new Request.Builder()
                .url(baseUrl + TestConfig.API_PREFIX + endpoint)
                .put(body)
                .header(TestConfig.HEADER_CONTENT_TYPE, TestConfig.CONTENT_TYPE_JSON);

        if (accessToken != null) {
            requestBuilder.header(TestConfig.HEADER_AUTHORIZATION, "Bearer " + accessToken);
        }

        return httpClient.newCall(requestBuilder.build()).execute();
    }

    /**
     * Parse response body to a specific class
     */
    public <T> T parseResponse(Response response, Class<T> responseClass) throws IOException {
        String responseBody = response.body().string();
        return objectMapper.readValue(responseBody, responseClass);
    }

    /**
     * Get response body as string
     */
    public String getResponseBody(Response response) throws IOException {
        return response.body().string();
    }

    public void close() {
        // OkHttpClient doesn't need explicit closing, but can shutdown executors
        httpClient.dispatcher().executorService().shutdown();
        httpClient.connectionPool().evictAll();
    }
}
