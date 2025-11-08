package com.finsync.bankingsystem.gateway.controller;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.data.redis.core.RedisTemplate;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.time.LocalDateTime;
import java.time.ZoneId;
import java.util.HashMap;
import java.util.Map;

/**
 * REST Controller for health check and system status endpoints.
 * Provides basic health check and detailed system diagnostics.
 */
@Slf4j
@RestController
@RequestMapping("/health")
@RequiredArgsConstructor
public class HealthController {

    @Autowired
    private final JdbcTemplate jdbcTemplate;

    @Autowired(required = false)
    private final RedisTemplate<String, String> redisTemplate;

    /**
     * Basic health check endpoint.
     * Returns simple UP status with readiness and liveness info for load balancers and monitoring tools.
     * 
     * GET /health
     * 
     * @return Simple health status with readiness and liveness
     */
    @GetMapping
    public ResponseEntity<Map<String, Object>> health() {
        Map<String, Object> health = new HashMap<>();
        
        // Check if system is ready
        boolean isReady = checkReadiness();
        
        health.put("status", isReady ? "UP" : "DEGRADED");
        health.put("ready", isReady);
        health.put("live", true);
        health.put("uptime", getUptime());
        health.put("timestamp", LocalDateTime.now());
        health.put("service", "Banking System API Gateway");
        health.put("version", "1.0.0");
        
        HttpStatus status = isReady ? HttpStatus.OK : HttpStatus.SERVICE_UNAVAILABLE;
        return ResponseEntity.status(status).body(health);
    }

    /**
     * Detailed health check endpoint with dependency checks, readiness, and liveness info.
     * Checks database and Redis connectivity, memory status, uptime, and readiness.
     * 
     * GET /health/details
     * 
     * @return Detailed health status including all dependencies, readiness, and liveness
     */
    @GetMapping("/details")
    public ResponseEntity<Map<String, Object>> healthDetails() {
        Map<String, Object> health = new HashMap<>();
        Map<String, Object> checks = new HashMap<>();
        
        boolean allHealthy = true;
        
        // Application info
        health.put("service", "Banking System API Gateway");
        health.put("version", "1.0.0");
        health.put("timestamp", LocalDateTime.now());
        health.put("timezone", ZoneId.systemDefault().getId());
        health.put("uptime", getUptime());
        
        // Database health check
        Map<String, Object> dbHealth = checkDatabaseHealth();
        checks.put("database", dbHealth);
        if (!"UP".equals(dbHealth.get("status"))) {
            allHealthy = false;
        }
        
        // Redis health check
        Map<String, Object> redisHealth = checkRedisHealth();
        checks.put("redis", redisHealth);
        // Only mark as unhealthy if Redis is configured but not responding
        // If Redis is not configured (UNAVAILABLE), don't affect overall health
        if ("DOWN".equals(redisHealth.get("status"))) {
            allHealthy = false;
        }
        
        // Memory status
        checks.put("memory", getMemoryStatus());
        
        // Readiness and liveness
        health.put("ready", allHealthy);
        health.put("live", true);
        
        // Overall status
        health.put("status", allHealthy ? "UP" : "DEGRADED");
        health.put("checks", checks);
        
        HttpStatus status = allHealthy ? HttpStatus.OK : HttpStatus.SERVICE_UNAVAILABLE;
        return ResponseEntity.status(status).body(health);
    }

    /**
     * Check if the application is ready to serve traffic.
     * Checks database and Redis connectivity.
     * 
     * @return true if ready, false otherwise
     */
    private boolean checkReadiness() {
        boolean isReady = true;
        
        // Check database connection
        try {
            jdbcTemplate.queryForObject("SELECT 1", Integer.class);
        } catch (Exception e) {
            log.error("Database not ready", e);
            isReady = false;
        }
        
        // Check Redis connection (only if available)
        if (redisTemplate != null) {
            try {
                if (redisTemplate.getConnectionFactory() != null) {
                    redisTemplate.getConnectionFactory().getConnection().ping();
                } else {
                    isReady = false;
                }
            } catch (Exception e) {
                log.error("Redis not ready", e);
                isReady = false;
            }
        }
        
        return isReady;
    }

    /**
     * Check database connectivity and status.
     * 
     * @return Database health information
     */
    private Map<String, Object> checkDatabaseHealth() {
        Map<String, Object> dbHealth = new HashMap<>();
        
        try {
            // Test database connection
            Integer result = jdbcTemplate.queryForObject("SELECT 1", Integer.class);
            
            if (result != null && result == 1) {
                dbHealth.put("status", "UP");
                
                // Get database product name from connection metadata
                try {
                    String dbProduct = jdbcTemplate.execute((java.sql.Connection conn) -> 
                        conn.getMetaData().getDatabaseProductName());
                    dbHealth.put("database", dbProduct);
                    
                    // Try to get version using connection metadata
                    String dbVersion = jdbcTemplate.execute((java.sql.Connection conn) -> 
                        conn.getMetaData().getDatabaseProductVersion());
                    dbHealth.put("version", dbVersion);
                } catch (Exception e) {
                    log.debug("Could not retrieve database metadata", e);
                    dbHealth.put("database", "Unknown");
                }
                
                // Check if basic queries work (table existence check)
                try {
                    // Try to query a system table that exists in most databases
                    jdbcTemplate.queryForObject(
                        "SELECT COUNT(*) FROM information_schema.tables WHERE table_schema != 'information_schema'", 
                        Integer.class);
                    dbHealth.put("queryable", true);
                } catch (Exception e) {
                    log.debug("Could not query database tables", e);
                }
            } else {
                dbHealth.put("status", "DOWN");
                dbHealth.put("error", "Unexpected query result");
            }
        } catch (Exception e) {
            log.error("Database health check failed", e);
            dbHealth.put("status", "DOWN");
            dbHealth.put("error", e.getMessage());
        }
        
        return dbHealth;
    }

    /**
     * Check Redis connectivity and status.
     * 
     * @return Redis health information
     */
    @SuppressWarnings("null")
    private Map<String, Object> checkRedisHealth() {
        Map<String, Object> redisHealth = new HashMap<>();
        
        // Check if Redis is available
        if (redisTemplate == null) {
            redisHealth.put("status", "UNAVAILABLE");
            redisHealth.put("message", "Redis not configured");
            return redisHealth;
        }
        
        try {
            // Check if connection factory is available
            if (redisTemplate.getConnectionFactory() == null) {
                redisHealth.put("status", "DOWN");
                redisHealth.put("error", "Redis connection factory not available");
                return redisHealth;
            }
            
            // Test Redis connection with PING
            var connectionFactory = redisTemplate.getConnectionFactory();
            String pong = connectionFactory.getConnection().ping();
            
            if ("PONG".equalsIgnoreCase(pong)) {
                redisHealth.put("status", "UP");
                redisHealth.put("cache", "Redis");
                
                // Get Redis info - use exists to estimate keys
                try {
                    // Check if we can perform operations
                    redisTemplate.hasKey("health:check");
                    redisHealth.put("operational", true);
                } catch (Exception e) {
                    log.debug("Could not verify Redis operations", e);
                }
            } else {
                redisHealth.put("status", "DOWN");
                redisHealth.put("error", "Unexpected PING response");
            }
        } catch (Exception e) {
            log.error("Redis health check failed", e);
            redisHealth.put("status", "DOWN");
            redisHealth.put("error", e.getMessage());
        }
        
        return redisHealth;
    }

    /**
     * Get JVM memory status.
     * 
     * @return Memory information
     */
    private Map<String, Object> getMemoryStatus() {
        Map<String, Object> memory = new HashMap<>();
        
        Runtime runtime = Runtime.getRuntime();
        long maxMemory = runtime.maxMemory();
        long allocatedMemory = runtime.totalMemory();
        long freeMemory = runtime.freeMemory();
        long usedMemory = allocatedMemory - freeMemory;
        
        memory.put("max", formatBytes(maxMemory));
        memory.put("allocated", formatBytes(allocatedMemory));
        memory.put("used", formatBytes(usedMemory));
        memory.put("free", formatBytes(freeMemory));
        memory.put("usagePercent", Math.round((usedMemory * 100.0) / maxMemory) + "%");
        
        return memory;
    }

    /**
     * Get application uptime (simplified).
     * 
     * @return Uptime message
     */
    private String getUptime() {
        long uptimeMillis = System.currentTimeMillis() - 
            java.lang.management.ManagementFactory.getRuntimeMXBean().getStartTime();
        
        long seconds = uptimeMillis / 1000;
        long minutes = seconds / 60;
        long hours = minutes / 60;
        long days = hours / 24;
        
        if (days > 0) {
            return String.format("%d days, %d hours", days, hours % 24);
        } else if (hours > 0) {
            return String.format("%d hours, %d minutes", hours, minutes % 60);
        } else if (minutes > 0) {
            return String.format("%d minutes, %d seconds", minutes, seconds % 60);
        } else {
            return String.format("%d seconds", seconds);
        }
    }

    /**
     * Format bytes to human-readable format.
     * 
     * @param bytes Number of bytes
     * @return Formatted string
     */
    private String formatBytes(long bytes) {
        if (bytes < 1024) return bytes + " B";
        int exp = (int) (Math.log(bytes) / Math.log(1024));
        String pre = "KMGTPE".charAt(exp - 1) + "";
        return String.format("%.2f %sB", bytes / Math.pow(1024, exp), pre);
    }
}
