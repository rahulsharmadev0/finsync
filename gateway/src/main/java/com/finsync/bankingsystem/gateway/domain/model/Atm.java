package com.finsync.bankingsystem.gateway.domain.model;

import java.math.BigDecimal;
import java.time.LocalDateTime;

import org.springframework.data.annotation.CreatedDate;
import org.springframework.data.annotation.Id;
import org.springframework.data.annotation.LastModifiedDate;
import org.springframework.data.relational.core.mapping.Column;
import org.springframework.data.relational.core.mapping.Table;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

/**
 * ATM entity mapped to the `atm` table.
 * - Uses nested static enums for enum columns as requested.
 * - MySQL POINT geo_coordinates is represented as a String (e.g., "latitude,longitude").
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
@Table("atm")
public class Atm {

	// Primary Key
	@Id
	@Column("atm_id")
	private String atmId;

	// Location
	@Column("address")
	private String address;

	// Represent POINT as string such as "12.9716,77.5946"
	@Column("geo_coordinates")
	private String geoCoordinates;

	// Optional branch link (FK), nullable
	@Column("branch_id")
	private String branchId;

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
}
