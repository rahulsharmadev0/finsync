package com.finsync.bankingsystem.gateway.domain.model;

import java.time.LocalDate;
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
 * Customer entity mapped to the `customer` table.
 * 
 * Represents a bank customer with personal, contact, address, and KYC
 * information.
 * 
 * Fields:
 * - customerId: Primary key (UUID).
 * - customerNumber: Public-facing unique identifier (e.g., CUST20251028123456).
 * - firstName, lastName: Customer full name.
 * - dateOfBirth: Birth date (must be 18+ years).
 * - gender: MALE, FEMALE, or OTHER.
 * - email: Unique email address.
 * - phone: Unique phone number.
 * - address, city, state, postalCode, country: Address details.
 * - kycStatus: KYC verification status (PENDING, APPROVED, REJECTED,
 * INCOMPLETE).
 * - kycApprovedDate: KYC approval timestamp.
 * - kycDocumentType: Document type used (AADHAAR, PAN, PASSPORT, etc.).
 * - kycDocumentNumber: Document number (sensitive - encrypted in production).
 * - customerStatus: Account status (ACTIVE, INACTIVE, SUSPENDED, CLOSED).
 * - createdAt, updatedAt: Audit timestamps.
 * 
 * Uses Spring Data JDBC with nested static enums (Gender, KycStatus,
 * CustomerStatus).
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
@Table("customer")
public class Customer implements Persistable<String> {

	// Primary Key - Spring Data JDBC will treat null as new entity
	@Id
	@Column("customer_id")
	private String customerId;

	@Builder.Default
	@Transient
	private boolean isNew = true;

	@Column("customer_number")
	private String customerNumber;

	@Column("first_name")
	private String firstName;

	@Column("last_name")
	private String lastName;

	@Column("date_of_birth")
	private LocalDate dateOfBirth;

	@Column("gender")
	private Gender gender;

	@Column("email")
	private String email;

	@Column("phone")
	private String phone;

	// Address Information
	@Column("address")
	private String address;

	@Column("city")
	private String city;

	@Column("state")
	private String state;

	@Column("postal_code")
	private String postalCode;

	@Column("country")
	private String country;

	// KYC Information
	@Column("kyc_status")
	@Builder.Default
	private KycStatus kycStatus = KycStatus.PENDING;

	@Column("kyc_approved_date")
	private LocalDateTime kycApprovedDate;

	@Column("kyc_document_type")
	private String kycDocumentType;

	@Column("kyc_document_number")
	private String kycDocumentNumber;

	// Customer Status
	@Column("customer_status")
	@Builder.Default
	private CustomerStatus customerStatus = CustomerStatus.ACTIVE;

	// Auditing
	@CreatedDate
	@Column("created_at")
	private LocalDateTime createdAt;

	@LastModifiedDate
	@Column("updated_at")
	private LocalDateTime updatedAt;

	// Nested static enums to align with SQL ENUM definitions
	public static enum Gender {
		MALE, FEMALE, OTHER
	}

	public static enum KycStatus {
		PENDING, APPROVED, REJECTED, INCOMPLETE
	}

	public static enum CustomerStatus {
		ACTIVE, INACTIVE, SUSPENDED, CLOSED
	}

	// Implement Persistable interface to control insert vs update
	@Override
	public String getId() {
		return customerId;
	}

	@Override
	public boolean isNew() {
		return isNew || createdAt == null;
	}

        public void markPersisted() {
		this.isNew = false;
	}

}