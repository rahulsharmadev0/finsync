package com.finsync.bankingsystem.cardnetwork;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.cache.annotation.EnableCaching;
import org.springframework.scheduling.annotation.EnableAsync;

/**
 * Card Network System Application
 * 
 * This microservice handles:
 * - Card validation and verification
 * - Transaction routing to issuer banks
 * - Withdrawal processing
 * - Deposit processing
 * - Fund transfer processing
 * - Transaction status tracking
 */
@SpringBootApplication
@EnableCaching
@EnableAsync
public class CardNetworkApplication {

	public static void main(String[] args) {
		SpringApplication.run(CardNetworkApplication.class, args);
	}

}
