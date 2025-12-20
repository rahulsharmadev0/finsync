package com.finsync.bankingsystem.gateway.domain.repository;

import com.finsync.bankingsystem.gateway.domain.entity.ExternalAuditEvent;
import org.springframework.data.repository.CrudRepository;
import org.springframework.stereotype.Repository;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;

/**
 * Repository for External Audit Events.
 * Tracks transactions facilitated by our system but not owned by us.
 */
@Repository
public interface ExternalAuditEventRepository extends CrudRepository<ExternalAuditEvent, String> {

    /**
     * Find event by external reference ID.
     */
    Optional<ExternalAuditEvent> findByExternalReferenceId(String externalReferenceId);

    /**
     * Find events by channel type and channel ID.
     */
    List<ExternalAuditEvent> findByChannelTypeAndChannelId(
            ExternalAuditEvent.ChannelType channelType, 
            String channelId);

    /**
     * Find events related to a specific account.
     */
    List<ExternalAuditEvent> findByRelatedAccountIdOrderByCreatedAtDesc(String relatedAccountId);

    /**
     * Find events within a time range.
     */
    List<ExternalAuditEvent> findByCreatedAtBetweenOrderByCreatedAtDesc(
            LocalDateTime startTime, 
            LocalDateTime endTime);

    /**
     * Find events by status.
     */
    List<ExternalAuditEvent> findByStatusOrderByCreatedAtDesc(ExternalAuditEvent.EventStatus status);
}
