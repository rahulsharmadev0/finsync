package com.finsync.bankingsystem.gateway.domain.entity;

import java.math.BigDecimal;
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
 * ATM entity mapped to the `atm` table.
 * 
 * Represents an ATM machine with location, status, and capabilities.
 * Address and GPS coordinates are normalized in separate `address` table.
 * 
 * Fields:
 * - atmId: Primary key (e.g., ATM-BLR-001).
 * - addressId: Foreign key reference to address table (includes GPS coordinates).
 * - ifscCode: IFSC code of the branch (null for offsite ATMs serving multiple banks).
 * - atmType: ONSITE (branch ATM) or OFFSITE (standalone).
 * - atmStatus: ONLINE, OFFLINE, MAINTENANCE, or OUT_OF_SERVICE.
 * - totalCashCapacity: Maximum cash the ATM can hold.
 * - currentCashBalance: Current cash available.
 * - cashWithdrawalEnabled: Is withdrawal service enabled.
 * - cashDepositEnabled: Is deposit service enabled.
 * - balanceInquiryEnabled: Is balance check enabled.
 * - miniStatementEnabled: Is mini statement enabled.
 * - pinChangeEnabled: Is PIN change enabled.
 * - lastMaintenanceAt: Last maintenance timestamp.
 * - nextMaintenanceAt: Next scheduled maintenance.
 * - lastCashRefilledAt: Last cash refill timestamp.
 * - createdAt, updatedAt: Audit timestamps.
 * 
 * Related Tables:
 * - address: ATM physical location and GPS coordinates (via addressId FK).
 * 
 * Operational Notes:
 * - ATM goes OFFLINE when cash balance is low.
 * - Services can be individually disabled for maintenance.
 * - Cash refill updates currentCashBalance and lastCashRefilledAt.
 * - IFSC code is NULL for offsite ATMs that serve multiple banks.
 * 
 * Uses Spring Data JDBC with nested static enums (AtmType, AtmStatus).
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
@Table("atm")
public class Atm implements Persistable<String> {

	//Primary Key
	@Id
	@Column("atm_id")
	private String atmId;
	
	@Builder.Default
	@Transient
	private boolean isNew = true;

	// Address (Foreign Key to address table)
	@Column("address_id")
	private String addressId;

	// IFSC code (nullable for offsite ATMs)
	@Column("ifsc_code")
	private String ifscCode;

	// Status & Type
	@Column("atm_type")
	@Builder.Default
	private AtmType atmType = AtmType.OFFSITE;

	@Column("atm_status")
	@Builder.Default
	private AtmStatus atmStatus = AtmStatus.ONLINE;

	// Cash Management
	@Column("total_cash_capacity")
	@Builder.Default
	private BigDecimal totalCashCapacity = BigDecimal.valueOf(2_000_000);

	@Column("current_cash_balance")
	@Builder.Default
	private BigDecimal currentCashBalance = BigDecimal.ZERO;

	// Supported Features
	@Column("cash_withdrawal_enabled")
	@Builder.Default
	private Boolean cashWithdrawalEnabled = Boolean.TRUE;

	@Column("cash_deposit_enabled")
	@Builder.Default
	private Boolean cashDepositEnabled = Boolean.FALSE;

	@Column("balance_inquiry_enabled")
	@Builder.Default
	private Boolean balanceInquiryEnabled = Boolean.TRUE;

	@Column("mini_statement_enabled")
	@Builder.Default
	private Boolean miniStatementEnabled = Boolean.TRUE;

	@Column("pin_change_enabled")
	@Builder.Default
	private Boolean pinChangeEnabled = Boolean.TRUE;

	// Metadata 
	@Column("last_maintenance_at")
	private LocalDateTime lastMaintenanceAt;

	@Column("next_maintenance_at")
	private LocalDateTime nextMaintenanceAt;

	@Column("last_cash_refilled_at")
	private LocalDateTime lastCashRefilledAt;

	// Auditing
	@CreatedDate
	@Column("created_at")
	private LocalDateTime createdAt;

	@LastModifiedDate
	@Column("updated_at")
	private LocalDateTime updatedAt;

	// Nested static enums for ENUM columns
	public static enum AtmType {
		ONSITE, OFFSITE
	}

	public static enum AtmStatus {
		ONLINE, OFFLINE, MAINTENANCE, OUT_OF_SERVICE
	}
	
	// Implement Persistable interface to control insert vs update
	@Override
	public String getId() {
		return atmId;
	}
	
	@Override
	public boolean isNew() {
		return isNew || createdAt == null;
	}

	public void markPersisted() {
		this.isNew = false;
	}

}
