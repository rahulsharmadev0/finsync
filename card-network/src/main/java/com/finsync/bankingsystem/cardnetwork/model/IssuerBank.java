package com.finsync.bankingsystem.cardnetwork.model;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;
import org.springframework.data.annotation.Id;
import org.springframework.data.relational.core.mapping.Table;

import java.time.LocalDateTime;

/**
 * Issuer Bank entity for routing transactions
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
@Table("issuer_banks")
public class IssuerBank {
    
    @Id
    private String bankId; // Business identifier as primary key
    
    private String bankName;
    private String bankCode;
    private String grpcEndpoint;
    private String restEndpoint;
    private boolean isActive;
    private String country;
    private String supportedCardTypes; // Comma-separated: VISA,MASTERCARD,RUPAY
    private LocalDateTime createdAt;
    private LocalDateTime updatedAt;
}
