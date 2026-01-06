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
 * Branch entity mapped to the `branch` table.
 * 
 * Represents a bank branch with location, contact, and service details.
 * Address is normalized in separate `address` table.
 * 
 * Fields:
 * - branchId: Primary key (e.g., BRANCH-HDFC-MUM-001).
 * - ifscCode: Unique IFSC code (format: XXXX0XXXXXX).
 * - branchName: Official name of the branch.
 * - branchType: Branch category (MAIN, URBAN, RURAL, EXTENSION).
 * - addressId: Foreign key reference to address table.
 * - managerName: Branch manager name.
 * - contactPhone: Branch contact phone.
 * - contactEmail: Branch email address.
 * - servicesOffered: Available services (comma-separated).
 * - workingHours: Branch operating hours.
 * - establishedDate: Date when branch was established.
 * - isActive: Whether branch is operational.
 * - createdAt, updatedAt: Audit timestamps.
 * 
 * Related Tables:
 * - address: Branch physical location (via addressId FK).
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
@Table("branch")
public class Branch implements Persistable<String> {
	
	@Id
	@Column("branch_id")
	private String branchId;
	
	@Builder.Default
	@Transient
	private boolean isNew = true;
	
	// Core Identifiers
	@Column("ifsc_code")
	private String ifscCode;
	
	@Column("branch_name")
	private String branchName;
	
	@Column("branch_type")
	private BranchType branchType;
	
	// Address (Foreign Key to address table)
	@Column("address_id")
	private String addressId;
	
	// Contact Information
	@Column("manager_name")
	private String managerName;
	
	@Column("contact_phone")
	private String contactPhone;
	
	@Column("contact_email")
	private String contactEmail;
	
	// Branch Capabilities
	@Column("services_offered")
	private String servicesOffered;
	
	@Column("working_hours")
	private String workingHours;
	
	// Metadata
	@Column("established_date")
	private LocalDate establishedDate;
	
	@Column("is_active")
	@Builder.Default
	private Boolean isActive = Boolean.TRUE;
	
	@CreatedDate
	@Column("created_at")
	private LocalDateTime createdAt;
	
	@LastModifiedDate
	@Column("updated_at")
	private LocalDateTime updatedAt;
	
	// Spring Data JDBC Persistable implementation
	@Override
	public String getId() {
		return branchId;
	}
	
	@Override
	public boolean isNew() {
		return isNew;
	}
	
	/**
	 * Mark entity as persisted (not new).
	 */
	public void markAsNotNew() {
		this.isNew = false;
	}
	
	// Nested Enums
	public enum BranchType {
		MAIN,      // Head office or main branch
		URBAN,     // Urban branch in cities
		RURAL,     // Rural branch in villages
		EXTENSION  // Extension counter
	}
}
