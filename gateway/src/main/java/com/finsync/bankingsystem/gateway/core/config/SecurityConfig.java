package com.finsync.bankingsystem.gateway.core.config;

import com.finsync.bankingsystem.gateway.core.security.JwtAuthenticationFilter;
import lombok.RequiredArgsConstructor;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.context.annotation.Profile;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.config.annotation.web.configuration.EnableWebSecurity;
import org.springframework.security.config.http.SessionCreationPolicy;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.security.web.SecurityFilterChain;
import org.springframework.security.web.authentication.UsernamePasswordAuthenticationFilter;

/**
 * Security configuration for the API Gateway.
 * 
 * Authentication Strategy:
 * - API endpoints (/api/**): JWT-based authentication with role-based access control
 * - ATM endpoints (/atm/**): Session-based authentication with PIN verification
 * 
 * Production considerations:
 * - Enable HTTPS/TLS for all endpoints
 * - Consider mTLS for ATM operations
 * - Implement certificate validation
 * - Enable OCSP/CRL checking
 * - Add rate limiting
 * - Enable audit logging
 */
@Configuration
@EnableWebSecurity
@RequiredArgsConstructor
public class SecurityConfig {
    
    private final JwtAuthenticationFilter jwtAuthenticationFilter;
    
    @Bean
    public PasswordEncoder passwordEncoder() {
        return new BCryptPasswordEncoder();
    }
    
    /**
     * Production security configuration with proper authentication.
     */
    @Bean
    @Profile("!test")
    public SecurityFilterChain securityFilterChain(HttpSecurity http) throws Exception {
        http
            .csrf(csrf -> csrf.disable()) // Disable CSRF for stateless APIs (use for session-based if needed)
            .sessionManagement(session -> session.sessionCreationPolicy(SessionCreationPolicy.STATELESS))
            .authorizeHttpRequests(auth -> auth
                // Public endpoints - No authentication required
                .requestMatchers("/api/auth/login", "/api/auth/refresh", "/api/auth/logout",
                               "/api/auth/register", "/api/auth/forgot-password", 
                               "/api/auth/reset-password").permitAll()
                
                // Health endpoints - Public for monitoring and load balancers
                .requestMatchers("/health", "/health/**").permitAll()
                
                // ATM endpoints - Session-based authentication (handled in service layer)
                // ATM auth endpoints are public for initial authentication
                .requestMatchers("/atm/auth/init", "/atm/auth/pin").permitAll()
                
                // ATM transaction endpoints - Require valid session (validated in service)
                .requestMatchers("/atm/**").permitAll() // Session validation done in service layer
                
                // API endpoints - Require JWT authentication with roles
                .requestMatchers("/api/customers/**").hasAnyRole("ADMIN", "TELLER")
                .requestMatchers("/api/accounts/**").hasAnyRole("ADMIN", "TELLER")
                .requestMatchers("/api/cards/**").hasAnyRole("ADMIN", "TELLER")
                .requestMatchers("/api/transactions/**").hasAnyRole("ADMIN", "TELLER", "CUSTOMER")
                .requestMatchers("/api/auth/me").authenticated()
                
                // Any other request requires authentication
                .anyRequest().authenticated()
            )
            // Add JWT filter before UsernamePasswordAuthenticationFilter
            .addFilterBefore(jwtAuthenticationFilter, UsernamePasswordAuthenticationFilter.class);
        
        return http.build();
    }
    
    /**
     * Test security configuration - permits all for testing.
     */
    @Bean
    @Profile("test")
    public SecurityFilterChain testSecurityFilterChain(HttpSecurity http) throws Exception {
        http
            .csrf(csrf -> csrf.disable())
            .sessionManagement(session -> session.sessionCreationPolicy(SessionCreationPolicy.STATELESS))
            .authorizeHttpRequests(auth -> auth
                .anyRequest().permitAll()
            );
        
        return http.build();
    }
}
