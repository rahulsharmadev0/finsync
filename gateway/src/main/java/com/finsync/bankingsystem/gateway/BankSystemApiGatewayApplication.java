package com.finsync.bankingsystem.gateway;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.scheduling.annotation.EnableScheduling;

@SpringBootApplication
@EnableScheduling
public class BankSystemApiGatewayApplication {

	public static void main(String[] args) {

		
		SpringApplication.run(BankSystemApiGatewayApplication.class, args);
	}

}
