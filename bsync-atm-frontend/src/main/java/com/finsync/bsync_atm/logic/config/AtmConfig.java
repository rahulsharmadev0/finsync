package com.finsync.bsync_atm.logic.config;

import java.io.IOException;
import java.io.InputStream;
import java.util.Properties;

/**
 * Configuration manager for ATM application.
 * Now a Spring-managed singleton bean instead of manual singleton pattern.
 */
public class AtmConfig {
    
    private Properties properties;
    
    private static final String CONFIG_FILE = "atm.properties";
    private static final String DEFAULT_API_BASE_URL = "http://localhost:8080";
    private static final String DEFAULT_ATM_ID = "ATM-001";
    private static final String DEFAULT_GRPC_HOST = "localhost";
    private static final int DEFAULT_GRPC_PORT = 9091;
    
    public AtmConfig() {
        loadProperties();
    }
    
    private void loadProperties() {
        properties = new Properties();
        
        try (InputStream input = getClass().getClassLoader().getResourceAsStream(CONFIG_FILE)) {
            if (input != null) {
                properties.load(input);
            } else {
                System.out.println("Config file not found, using defaults");
                setDefaults();
            }
        } catch (IOException e) {
            System.err.println("Error loading config: " + e.getMessage());
            setDefaults();
        }
    }
    
    private void setDefaults() {
        properties.setProperty("api.base.url", DEFAULT_API_BASE_URL);
        properties.setProperty("atm.id", DEFAULT_ATM_ID);
        properties.setProperty("api.timeout.seconds", "30");
        properties.setProperty("api.cert.serial", "CERT-12345");
        properties.setProperty("grpc.host", DEFAULT_GRPC_HOST);
        properties.setProperty("grpc.port", String.valueOf(DEFAULT_GRPC_PORT));
    }
    
    public String getApiBaseUrl() {
        return properties.getProperty("api.base.url", DEFAULT_API_BASE_URL);
    }
    
    public String getAtmId() {
        return properties.getProperty("atm.id", DEFAULT_ATM_ID);
    }
    
    public int getApiTimeout() {
        return Integer.parseInt(properties.getProperty("api.timeout.seconds", "30"));
    }
    
    public String getCertSerial() {
        return properties.getProperty("api.cert.serial", "CERT-12345");
    }
    
    public String getAuthInitEndpoint() {
        return getApiBaseUrl() + "/atm/auth/init";
    }
    
    public String getPinVerifyEndpoint() {
        return getApiBaseUrl() + "/atm/auth/pin";
    }
    
    public String getSessionEndEndpoint() {
        return getApiBaseUrl() + "/atm/auth/session/end";
    }
    
    public String getGrpcHost() {
        return properties.getProperty("grpc.host", DEFAULT_GRPC_HOST);
    }
    
    public int getGrpcPort() {
        return Integer.parseInt(properties.getProperty("grpc.port", String.valueOf(DEFAULT_GRPC_PORT)));
    }
}
