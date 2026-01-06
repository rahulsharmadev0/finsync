package com.finsync.bankingsystem.gateway.domain.entity;

import lombok.*;
import org.springframework.data.annotation.Id;
import org.springframework.data.annotation.Transient;
import org.springframework.data.domain.Persistable;
import org.springframework.data.relational.core.mapping.Column;
import org.springframework.data.relational.core.mapping.Table;

import java.time.LocalDateTime;

/**
 * External Audit Event - Records transactions facilitated through our system
 * but not owned by us (we're not the system of record).
 * 
 * Use Cases:
 * - ATM transactions for external bank cards
 * - UPI transactions between external parties
 * - Card Network facilitation services
 * - Any transaction where we provide infrastructure but don't own accounts
 * 
 * This is NOT a financial transaction record - it's an audit trail of services
 * provided.
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
@Table("external_audit_events")
public class ExternalAuditEvent implements Persistable<String> {

    @Id
    @Column("event_id")
    private String eventId;

    @Transient
    @Builder.Default
    private boolean isNew = true;

    @Override
    public String getId() {
        return eventId;
    }

    @Override
    public boolean isNew() {
        return isNew;
    }

    public void markNotNew() {
        this.isNew = false;
    }

    /**
     * Type of service/channel that facilitated the transaction.
     * Examples: ATM, UPI, CARD_NETWORK, POS, etc.
     */
    @Column("channel_type")
    private ChannelType channelType;

    /**
     * Specific channel identifier (e.g., ATM ID, UPI VPA, POS terminal ID).
     */
    @Column("channel_id")
    private String channelId;

    /**
     * Type of operation performed.
     * Examples: WITHDRAWAL, DEPOSIT, TRANSFER, PAYMENT, etc.
     */
    @Column("operation_type")
    private OperationType operationType;

    /**
     * External transaction reference from the authoritative system.
     * (Card Network ID, UPI transaction ID, etc.)
     */
    @Column("external_reference_id")
    private String externalReferenceId;

    /**
     * Request payload sent to external system (JSON format).
     * Contains all request parameters for audit/debugging.
     */
    @Column("request_payload")
    private String requestPayload;

    /**
     * Response received from external system (JSON format).
     * Contains success/failure status and relevant response data.
     */
    @Column("response_payload")
    private String responsePayload;

    /**
     * Final status of the operation.
     */
    @Column("status")
    private EventStatus status;

    /**
     * Optional: If one party is our customer, record their account ID.
     */
    @Column("related_account_id")
    private String relatedAccountId;

    /**
     * Brief description/remarks about the event.
     */
    @Column("remarks")
    private String remarks;

    /**
     * Timestamp when the event was created.
     */
    @Column("created_at")
    private LocalDateTime createdAt;

    /**
     * Optional: Processing duration in milliseconds.
     */
    @Column("processing_time_ms")
    private Long processingTimeMs;

    public enum ChannelType {
        ATM,
        UPI,
        CARD_NETWORK,
        POS,
        MOBILE_APP,
        WEB,
        API
    }

    public enum OperationType {
        WITHDRAWAL,
        DEPOSIT,
        TRANSFER,
        PAYMENT,
        BALANCE_INQUIRY,
        PIN_CHANGE,
        MINI_STATEMENT
    }

    public enum EventStatus {
        SUCCESS,
        FAILED,
        PENDING,
        TIMEOUT,
        DECLINED
    }
}
