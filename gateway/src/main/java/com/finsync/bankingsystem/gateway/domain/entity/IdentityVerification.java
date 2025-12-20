package com.finsync.bankingsystem.gateway.domain.entity;

import java.time.LocalDateTime;

import org.springframework.data.annotation.CreatedDate;
import org.springframework.data.annotation.Id;
import org.springframework.data.annotation.LastModifiedDate;
import org.springframework.data.annotation.Transient;
import org.springframework.data.domain.Persistable;
import org.springframework.data.relational.core.mapping.Column;
import org.springframework.data.relational.core.mapping.Table;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

/**
 * Identity Verification entity mapped to the `identity_verification` table.
 * 
 * Generic verification system for all entity types (customers, employees, businesses).
 * Supports multiple verification types (KYC, KYB, AML, CKYC).
 * 
 * Fields:
 * - verificationId: Primary key (UUID format).
 * - entityType: Type of entity (CUSTOMER, EMPLOYEE, BUSINESS).
 * - entityId: Reference to entity (customer_id, employee_id, etc.).
 * - verificationType: Type of verification (KYC, KYB, AML, CKYC).
 * - documentType: Document used (AADHAAR, PAN, PASSPORT, etc.).
 * - documentNumber: Document identification number.
 * - status: Verification status (PENDING, VERIFIED, REJECTED, EXPIRED).
 * - verifiedBy: Verification authority (e.g., UIDAI, Income Tax Dept).
 * - verifiedAt: Verification completion timestamp.
 * - expiresAt: Verification expiry timestamp (if applicable).
 * - metadata: Additional verification data as JSON.
 * - createdAt, updatedAt: Audit timestamps.
 * 
 * Unique Constraint:
 * - Only one active verification per (entity_type, entity_id, verification_type).
 * 
 * Usage:
 * - Customer KYC verification
 * - Employee background checks
 * - Business KYB verification
 * - AML (Anti-Money Laundering) checks
 * - CKYC (Central KYC) records
 * 
 * Uses Spring Data JDBC with Persistable interface for insert/update control.
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
@Table("identity_verification")
public class IdentityVerification implements Persistable<String> {
	
	@Id
	@Column("verification_id")
	private String verificationId;
	
	@Builder.Default
	@Transient
	private boolean isNew = true;
	
	// Polymorphic Target
	@Column("entity_type")
	private EntityType entityType;
	
	@Column("entity_id")
	private String entityId;
	
	// Verification Type
	@Column("verification_type")
	private VerificationType verificationType;
	
	// Document Details
	@Column("document_type")
	private String documentType;
	
	@Column("document_number")
	private String documentNumber;
	
	// Verification Status
	@Column("status")
	@Builder.Default
	private VerificationStatus status = VerificationStatus.PENDING;
	
	@Column("verified_by")
	private String verifiedBy;
	
	@Column("verified_at")
	private LocalDateTime verifiedAt;
	
	@Column("expires_at")
	private LocalDateTime expiresAt;
	
	// Flexible Metadata (stored as JSON in database)
	// Note: Spring Data JDBC may need custom converter for JsonNode
	// For now, we'll use String and handle JSON serialization in service layer
	@Column("metadata")
	private String metadata; // JSON string
	
	// Auditing
	@CreatedDate
	@Column("created_at")
	private LocalDateTime createdAt;
	
	@LastModifiedDate
	@Column("updated_at")
	private LocalDateTime updatedAt;
	
	// Nested static enums to align with SQL ENUM definitions
	
	/**
	 * Entity type enum - Type of entity being verified.
	 */
	public enum EntityType {
		CUSTOMER,   // Bank customer
		EMPLOYEE,   // Bank employee
		BUSINESS    // Business/Corporate customer
	}
	
	/**
	 * Verification type enum - Type of verification process.
	 */
	public enum VerificationType {
		KYC,   // Know Your Customer
		KYB,   // Know Your Business
		AML,   // Anti-Money Laundering
		CKYC   // Central KYC (India)
	}
	
	/**
	 * Verification status enum - Current status of verification.
	 */
	public enum VerificationStatus {
		PENDING,   // Verification initiated, pending review
		VERIFIED,  // Verification completed successfully
		REJECTED,  // Verification failed or rejected
		EXPIRED    // Verification expired (needs renewal)
	}
	
	// Implement Persistable interface to control insert vs update
	@Override
	public String getId() {
		return verificationId;
	}
	
	@Override
	public boolean isNew() {
		return isNew || createdAt == null;
	}
	
	public void markAsNotNew() {
		this.isNew = false;
	}
	
	/**
	 * Check if verification is currently valid.
	 * 
	 * @return true if status is VERIFIED and not expired
	 */
	public boolean isValid() {
		if (status != VerificationStatus.VERIFIED) {
			return false;
		}
		if (expiresAt != null && LocalDateTime.now().isAfter(expiresAt)) {
			return false;
		}
		return true;
	}
	
	/**
	 * Check if verification has expired.
	 * 
	 * @return true if expiry date is set and has passed
	 */
	public boolean isExpired() {
		return expiresAt != null && LocalDateTime.now().isAfter(expiresAt);
	}
}
