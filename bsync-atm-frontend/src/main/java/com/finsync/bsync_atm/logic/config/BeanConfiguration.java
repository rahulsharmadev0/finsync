package com.finsync.bsync_atm.logic.config;

import org.springframework.beans.factory.config.PropertyPlaceholderConfigurer;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.core.io.ClassPathResource;

/**
 * Spring Bean Configuration for ATM Application.
 * 
 * Converts all singleton beans to Spring-managed singleton beans.
 * This provides:
 * - Centralized lifecycle management
 * - Better testability with mock support
 * - Thread-safe singleton scope by default
 * - Proper cleanup on application shutdown
 */
@Configuration
public class BeanConfiguration {

    /**
     * Enable property placeholder resolution from atm.properties
     */
    @Bean
    public static PropertyPlaceholderConfigurer propertyPlaceholderConfigurer() {
        PropertyPlaceholderConfigurer configurer = new PropertyPlaceholderConfigurer();
        configurer.setLocation(new ClassPathResource("atm.properties"));
        configurer.setIgnoreResourceNotFound(true);
        return configurer;
    }

    /**
     * ATM Configuration bean - loads from atm.properties
     */
    @Bean
    public AtmConfig atmConfig() {
        return new AtmConfig();
    }

    /**
     * HSM Configuration bean - loads HSM keys for PIN encryption
     */
    @Bean
    public HsmConfig hsmConfig() {
        return new HsmConfig();
    }

    /**
     * HSM Service bean - provides PIN encryption
     * Depends on HsmConfig
     */
    @Bean
    public com.finsync.bsync_atm.logic.service.HsmService hsmService(HsmConfig hsmConfig) {
        return new com.finsync.bsync_atm.logic.service.HsmService(hsmConfig);
    }

    /**
     * Gateway gRPC Client bean - communicates with banking backend
     * Depends on AtmConfig
     */
    @Bean
    public com.finsync.bsync_atm.logic.service.GatewayGrpcClient gatewayGrpcClient(AtmConfig atmConfig) {
        return new com.finsync.bsync_atm.logic.service.GatewayGrpcClient(atmConfig);
    }

    /**
     * ATM Session Manager bean - manages ATM session state
     * Singleton scope (default) ensures one instance per application
     */
    @Bean
    public com.finsync.bsync_atm.logic.service.AtmSessionManager atmSessionManager() {
        return new com.finsync.bsync_atm.logic.service.AtmSessionManager();
    }
}
