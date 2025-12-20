package com.finsync.bankingsystem.gateway.domain.entity;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.Objects;
import java.util.UUID;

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
 * Transaction entity mapped to the `transaction` table.
 * 
 * Represents a financial transaction (withdrawal, deposit, transfer, payment).
 * 
 * Fields:
 * - transactionId: Primary key (UUID).
 * - senderAccountId: Source account (null for deposits).
 * - receiverAccountId: Destination account (null for withdrawals).
 * - transactionType: DEBIT, CREDIT, TRANSFER, WITHDRAWAL, DEPOSIT, PAYMENT, or
 * REFUND.
 * - amount: Transaction amount.
 * - currency: Currency code (INR, USD, etc.).
 * - channelType: ATM, UPI, NEFT, RTGS, or IMPS.
 * - channelId: Channel identifier (ATM ID, UPI reference, etc.).
 * - transactionStatus: PENDING, APPROVED, DECLINED, FAILED, REVERSED, or
 * FLAGGED.
 * - geoLocation: Transaction location coordinates.
 * - ipAddress: Client IP address.
 * - deviceId: Device identifier.
 * - senderBalanceBefor e, senderBalanceAfter: Sender's balance snapshots.
 * - receiverBalanceBefore, receiverBalanceAfter: Receiver's balance snapshots.
 * - remarks: Transaction notes.
 * - createdAt, updatedAt: Audit timestamps.
 * 
 * Audit Trail:
 * - Balance snapshots enable transaction verification and rollback.
 * - Geo-location and device ID help detect fraud.
 * - Immutable once created (updates only for status changes).
 * 
 * Uses Spring Data JDBC with nested static enums (TransactionType, ChannelType,
 * TransactionStatus).
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
@Table("transaction")
public class Transaction implements Persistable<String> {

	// Primary Key
	@Id
	@Column("transaction_id")
	private String transactionId;

	@Builder.Default
	@Transient
	private boolean isNew = true;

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
	@Builder.Default
	private LocalDateTime createdAt = LocalDateTime.now();

	@LastModifiedDate
	@Column("updated_at")
	@Builder.Default
	private LocalDateTime updatedAt = LocalDateTime.now();

	@Override
	public String getId() {
		return transactionId;
	}

	@Override
	public boolean isNew() {
		return isNew || createdAt == null;
	}

	public void markPersisted() {
		this.isNew = false;
	}

	public static TransactionBuilder builderForChannel(ChannelType channelType) {
		Objects.requireNonNull(channelType, "channelType must not be null");
		return Transaction.builder()
				.transactionId(generateTransactionId(channelType))
				.channelType(channelType);
	}

	/**
	 * Generate a unique transaction ID based on channel type.
	 * Format: {CHANNEL_TYPE}:{UUID_WITHOUT_DASHES}
	 * 
	 * Examples:
	 * - ATM:a1b2c3d4e5f67890abcdef1234567890
	 * - UPI:f1e2d3c4b5a67890fedcba0987654321
	 * 
	 * @param channelType The channel type for this transaction
	 * @return A unique transaction ID
	 */
	public static String generateTransactionId(ChannelType channelType) {
		Objects.requireNonNull(channelType, "channelType must not be null");
		return channelType.name() + ":" + UUID.randomUUID().toString().replaceAll("-", "");
	}

	// Nested static enums for ENUM columns
	public static enum TransactionType {
		DEBIT, CREDIT, TRANSFER, WITHDRAWAL, DEPOSIT, PAYMENT, REFUND
	}
	//! TODO: SELF REVIEW: Added CARD_NETWORK to ChannelType enum
	public static enum ChannelType {
		ATM, UPI, NEFT, RTGS, IMPS, CARD_NETWORK
	}

	public static enum TransactionStatus {
		PENDING, APPROVED, DECLINED, FAILED, REVERSED, FLAGGED
	}
}
