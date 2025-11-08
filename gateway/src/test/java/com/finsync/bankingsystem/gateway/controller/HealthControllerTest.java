package com.finsync.bankingsystem.gateway.controller;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;
import static org.hamcrest.Matchers.*;

/**
 * Integration tests for HealthController.
 * Tests all health check endpoints.
 */
@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
@DisplayName("Health Controller Tests")
class HealthControllerTest {

    @Autowired
    private MockMvc mockMvc;

    @Test
    @DisplayName("Should return UP status for basic health check with readiness and liveness")
    void testBasicHealthCheck() throws Exception {
        mockMvc.perform(get("/health"))
            .andExpect(jsonPath("$.status", anyOf(is("UP"), is("DEGRADED"))))
            .andExpect(jsonPath("$.service", is("Banking System API Gateway")))
            .andExpect(jsonPath("$.version", is("1.0.0")))
            .andExpect(jsonPath("$.timestamp").exists())
            .andExpect(jsonPath("$.ready").exists())
            .andExpect(jsonPath("$.live", is(true)))
            .andExpect(jsonPath("$.uptime").exists());
    }

    @Test
    @DisplayName("Should return detailed health with database, Redis checks, readiness, and liveness")
    void testDetailedHealthCheck() throws Exception {
        mockMvc.perform(get("/health/details"))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.status", anyOf(is("UP"), is("DEGRADED"))))
            .andExpect(jsonPath("$.service", is("Banking System API Gateway")))
            .andExpect(jsonPath("$.version", is("1.0.0")))
            .andExpect(jsonPath("$.timestamp").exists())
            .andExpect(jsonPath("$.timezone").exists())
            .andExpect(jsonPath("$.uptime").exists())
            .andExpect(jsonPath("$.ready").exists())
            .andExpect(jsonPath("$.live", is(true)))
            .andExpect(jsonPath("$.checks").exists())
            .andExpect(jsonPath("$.checks.database").exists())
            .andExpect(jsonPath("$.checks.database.status").exists())
            .andExpect(jsonPath("$.checks.redis").exists())
            .andExpect(jsonPath("$.checks.redis.status").exists())
            .andExpect(jsonPath("$.checks.memory").exists())
            .andExpect(jsonPath("$.checks.memory.used").exists())
            .andExpect(jsonPath("$.checks.memory.usagePercent").exists());
    }

    @Test
    @DisplayName("Should return database health information")
    void testDatabaseHealthInDetails() throws Exception {
        mockMvc.perform(get("/health/details"))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.checks.database").exists())
            .andExpect(jsonPath("$.checks.database.status", anyOf(is("UP"), is("DOWN"))))
            .andExpect(jsonPath("$.checks.database.database").exists());
    }

    @Test
    @DisplayName("Should return Redis health information")
    void testRedisHealthInDetails() throws Exception {
        mockMvc.perform(get("/health/details"))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.checks.redis").exists())
            .andExpect(jsonPath("$.checks.redis.status", anyOf(is("UP"), is("DOWN"), is("UNAVAILABLE"))));
    }

    @Test
    @DisplayName("Should return memory status information")
    void testMemoryStatusInDetails() throws Exception {
        mockMvc.perform(get("/health/details"))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.checks.memory").exists())
            .andExpect(jsonPath("$.checks.memory.max").exists())
            .andExpect(jsonPath("$.checks.memory.allocated").exists())
            .andExpect(jsonPath("$.checks.memory.used").exists())
            .andExpect(jsonPath("$.checks.memory.free").exists())
            .andExpect(jsonPath("$.checks.memory.usagePercent").isString());
    }

    @Test
    @DisplayName("Should return uptime in basic health endpoint")
    void testUptimeInBasicHealth() throws Exception {
        mockMvc.perform(get("/health"))
            .andExpect(jsonPath("$.uptime").exists())
            .andExpect(jsonPath("$.uptime", matchesPattern(".*\\d+.*(second|minute|hour|day).*")));
    }

    @Test
    @DisplayName("Should return uptime in detailed health endpoint")
    void testUptimeInDetailedHealth() throws Exception {
        mockMvc.perform(get("/health/details"))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.uptime").exists())
            .andExpect(jsonPath("$.uptime", matchesPattern(".*\\d+.*(second|minute|hour|day).*")));
    }

    @Test
    @DisplayName("Health endpoints should be accessible without authentication")
    void testHealthEndpointsPublicAccess() throws Exception {
        // Basic health
        mockMvc.perform(get("/health"))
            .andExpect(jsonPath("$.status").exists());

        // Detailed health (can be 200 or 503 depending on dependencies)
        mockMvc.perform(get("/health/details"))
            .andExpect(jsonPath("$.status").exists());
    }

    @Test
    @DisplayName("Should include version in all health responses")
    void testVersionInResponses() throws Exception {
        // Basic health
        mockMvc.perform(get("/health"))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.version", is("1.0.0")));

        // Detailed health
        mockMvc.perform(get("/health/details"))
            .andExpect(jsonPath("$.version", is("1.0.0")));
    }

    @Test
    @DisplayName("Detailed health should return proper health status")
    void testDegradedHealthStatus() throws Exception {
        // This test will pass if either UP or DEGRADED is returned
        mockMvc.perform(get("/health/details"))
            .andExpect(jsonPath("$.status", anyOf(is("UP"), is("DEGRADED"))));
    }

    @Test
    @DisplayName("Should return consistent timestamp format")
    void testTimestampFormat() throws Exception {
        mockMvc.perform(get("/health"))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.timestamp").isNotEmpty())
            // Timestamp should be in ISO format
            .andExpect(jsonPath("$.timestamp", matchesPattern("\\d{4}-\\d{2}-\\d{2}T.*")));
    }
}
