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
 * Transaction entity mapped to the `transaction` table structure described.
 * Uses Spring Data JDBC and nested static enums for the ENUM columns.
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
@Table("transaction")
public class Transaction {

	// Primary Key
	@Id
	@Column("transaction_id")
	private String transactionId;

	// Transaction Parties (nullable for deposits/withdrawals respectively)
	@Column("sender_account_id")
	private String senderAccountId;

	@Column("receiver_account_id")
	private String receiverAccountId;

	// Transaction Details
	@Column("transaction_type")
	private TransactionType transactionType;

	@Column("amount")
	private BigDecimal amount;

	@Column("currency")
	@Builder.Default
	private String currency = "INR";

	// Channel Information
	@Column("channel_type")
	private ChannelType channelType;

	@Column("channel_id")
	private String channelId;

	// Transaction Status
	@Column("transaction_status")
	@Builder.Default
	private TransactionStatus transactionStatus = TransactionStatus.PENDING;

	// Geographic Information
	@Column("geo_location")
	private String geoLocation;

	@Column("ip_address")
	private String ipAddress;

	@Column("device_id")
	private String deviceId;

	// Balance Information (nullable)
	@Column("sender_balance_before")
	private BigDecimal senderBalanceBefore;

	@Column("sender_balance_after")
	private BigDecimal senderBalanceAfter;

	@Column("receiver_balance_before")
	private BigDecimal receiverBalanceBefore;

	@Column("receiver_balance_after")
	private BigDecimal receiverBalanceAfter;

	// Remarks
	@Column("remarks")
	private String remarks;

	// Auditing
	@CreatedDate
	@Column("created_at")
	private LocalDateTime createdAt;

	@LastModifiedDate
	@Column("updated_at")
	private LocalDateTime updatedAt;

	// Nested static enums for ENUM columns
	public static enum TransactionType {
		DEBIT, CREDIT, TRANSFER, WITHDRAWAL, DEPOSIT, PAYMENT, REFUND
	}

	public static enum ChannelType {
		ATM, UPI, NEFT, RTGS, IMPS
	}

	public static enum TransactionStatus {
		PENDING, APPROVED, DECLINED, FAILED, REVERSED, FLAGGED
	}
}
