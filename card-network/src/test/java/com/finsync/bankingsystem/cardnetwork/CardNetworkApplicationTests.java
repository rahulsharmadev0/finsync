package com.finsync.bankingsystem.cardnetwork;

import org.junit.jupiter.api.Test;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.TestPropertySource;

@SpringBootTest
@TestPropertySource(properties = {
    "spring.datasource.url=jdbc:h2:mem:testdb",
    "spring.datasource.driver-class-name=org.h2.Driver",
    "spring.sql.init.mode=never",
    "grpc.server.port=0",
    "spring.data.redis.host=localhost",
    "spring.data.redis.port=6379"
})
class CardNetworkApplicationTests {

	@Test
	void contextLoads() {
		// Test that the application context loads successfully
	}

}
