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
     * DataSource for MySQL Database
     * Connection to local ATM cash inventory database
     */
    @Bean
    public javax.sql.DataSource dataSource() {
        org.springframework.jdbc.datasource.DriverManagerDataSource dataSource = new org.springframework.jdbc.datasource.DriverManagerDataSource();
        dataSource.setDriverClassName("com.mysql.cj.jdbc.Driver");
        dataSource.setUrl("jdbc:mysql://localhost:3306/atm_local_db?serverTimezone=UTC");
        dataSource.setUsername("root");
        dataSource.setPassword("password");
        return dataSource;
    }

    /**
     * DAO Beans (Singleton - stateless, thread-safe)
     */
    @Bean
    public com.finsync.bsync_atm.domain.dao.CashInventoryDao cashInventoryDao(javax.sql.DataSource dataSource) {
        return new com.finsync.bsync_atm.domain.dao.CashInventoryDao(dataSource);
    }

    @Bean
    public com.finsync.bsync_atm.domain.dao.CassetteDao cassetteDao(javax.sql.DataSource dataSource) {
        return new com.finsync.bsync_atm.domain.dao.CassetteDao(dataSource);
    }

    @Bean
    public com.finsync.bsync_atm.domain.dao.CassetteTransactionDao cassetteTransactionDao(
            javax.sql.DataSource dataSource) {
        return new com.finsync.bsync_atm.domain.dao.CassetteTransactionDao(dataSource);
    }

    @Bean
    public com.finsync.bsync_atm.domain.dao.LowCashAlertDao lowCashAlertDao(javax.sql.DataSource dataSource) {
        return new com.finsync.bsync_atm.domain.dao.LowCashAlertDao(dataSource);
    }

    /**
     * Cash Inventory Manager bean - SESSION SCOPED
     * One instance per ATM machine (persists across all customers)
     */
    @Bean
    @org.springframework.context.annotation.Scope("session")
    public com.finsync.bsync_atm.logic.service.CashInventoryManager cashInventoryManager(
            AtmConfig atmConfig,
            com.finsync.bsync_atm.domain.dao.CashInventoryDao cashInventoryDao,
            com.finsync.bsync_atm.domain.dao.CassetteDao cassetteDao,
            com.finsync.bsync_atm.domain.dao.CassetteTransactionDao cassetteTransactionDao,
            com.finsync.bsync_atm.domain.dao.LowCashAlertDao lowCashAlertDao) {
        return new com.finsync.bsync_atm.logic.service.CashInventoryManager(
                atmConfig, cashInventoryDao, cassetteDao, cassetteTransactionDao, lowCashAlertDao);
    }

    /**
     * ATM Session Manager bean - SESSION SCOPED
     * Stores per-customer authentication data but session-scoped for ATM machine
     */
    @Bean
    @org.springframework.context.annotation.Scope("session")
    public com.finsync.bsync_atm.logic.service.AtmSessionManager atmSessionManager() {
        return new com.finsync.bsync_atm.logic.service.AtmSessionManager();
    }
}
