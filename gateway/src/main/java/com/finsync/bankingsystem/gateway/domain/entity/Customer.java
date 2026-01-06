package com.finsync.bankingsystem.gateway.domain.entity;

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
 * Represents a bank customer with personal information and contact details.
 * Address is normalized in separate `address` table.
 * KYC/verification is handled by `identity_verification` table.
 * 
 * Fields:
 * - customerId: Primary key (UUID).
 * - customerNumber: Public-facing unique identifier (e.g., CUST20251028123456).
 * - firstName, lastName: Customer full name.
 * - dateOfBirth: Birth date (must be 18+ years).
 * - gender: MALE, FEMALE, or OTHER.
 * - email: Unique email address.
 * - phone: Unique phone number.
 * - addressId: Foreign key reference to address table (optional during registration).
 * - customerStatus: Account status (ACTIVE, INACTIVE, SUSPENDED, CLOSED).
 * - createdAt, updatedAt: Audit timestamps.
 * 
 * Related Tables:
 * - address: Customer's address details (via addressId FK).
 * - identity_verification: Customer's KYC and verification records (polymorphic relationship).
 * 
 * Uses Spring Data JDBC with nested static enums (Gender, CustomerStatus).
 * 
 * Note: KycStatus enum removed - use IdentityVerification.VerificationStatus instead.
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

	// Address (Foreign Key to address table)
	@Column("address_id")
	private String addressId;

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

	public static enum CustomerStatus {
		ACTIVE, INACTIVE, SUSPENDED, CLOSED
	}
	
	/**
	 * @deprecated Use IdentityVerification.VerificationStatus instead.
	 * This enum is kept for backwards compatibility during migration.
	 * Will be removed in future version.
	 */
	@Deprecated(since = "3.0", forRemoval = true)
	public static enum KycStatus {
		PENDING, APPROVED, REJECTED, INCOMPLETE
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