package com.finsync.bankingsystem.gateway.feature.customer;

import com.finsync.bankingsystem.gateway.domain.entity.IdentityVerification;
import com.finsync.bankingsystem.gateway.domain.entity.IdentityVerification.EntityType;
import com.finsync.bankingsystem.gateway.domain.entity.IdentityVerification.VerificationStatus;
import com.finsync.bankingsystem.gateway.domain.entity.IdentityVerification.VerificationType;
import com.finsync.bankingsystem.gateway.domain.repository.IdentityVerificationRepository;
import com.finsync.bankingsystem.gateway.feature.customer.VerificationException;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.validation.annotation.Validated;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

/**
 * Service layer for identity verification operations.
 * 
 * Provides generic verification management for all entity types (customers,
 * employees, businesses).
 * Supports multiple verification types (KYC, KYB, AML, CKYC).
 * 
 * @author Banking System
 * @version 3.0
 */
@Slf4j
@Service
@Validated
@RequiredArgsConstructor
public class IdentityVerificationService {

    private final IdentityVerificationRepository verificationRepository;

    /**
     * Create a new identity verification record.
     * 
     * @param verification Verification details
     * @return Created verification record
     */
    @Transactional
    public IdentityVerification createVerification(IdentityVerification verification) {
        log.info("Creating {} verification for {} with ID: {}",
                verification.getVerificationType(),
                verification.getEntityType(),
                verification.getEntityId());

        // Generate verification ID if not provided
        if (verification.getVerificationId() == null || verification.getVerificationId().isEmpty()) {
            verification.setVerificationId(UUID.randomUUID().toString());
        }

        // Set default status if not provided
        if (verification.getStatus() == null) {
            verification.setStatus(VerificationStatus.PENDING);
        }

        // Check if active verification already exists for this entity/type combination
        Optional<IdentityVerification> existing = verificationRepository.findByEntityAndType(
                verification.getEntityType(),
                verification.getEntityId(),
                verification.getVerificationType());

        if (existing.isPresent() && existing.get().getStatus() != VerificationStatus.REJECTED) {
            log.warn("Active verification already exists: {}", existing.get().getVerificationId());
            throw new RuntimeException(
                    String.format("Active %s verification already exists for %s: %s",
                            verification.getVerificationType(),
                            verification.getEntityType(),
                            verification.getEntityId()));
        }

        // Save verification
        IdentityVerification saved = verificationRepository.save(verification);

        log.info("Verification created successfully: verificationId={}", saved.getVerificationId());
        return saved;
    }

    /**
     * Verify/approve a pending verification.
     * 
     * @param verificationId Verification ID
     * @param verifiedBy     Authority that verified (e.g., UIDAI, Income Tax Dept)
     * @return Verified verification record
     * @throws BusinessException if verification not found or already processed
     */
    @Transactional
    public IdentityVerification verifyDocument(String verificationId, String verifiedBy) {
        log.info("Verifying document: verificationId={}, verifiedBy={}", verificationId, verifiedBy);

        IdentityVerification verification = verificationRepository.findById(verificationId)
                .orElseThrow(() -> new VerificationException.VerificationNotFoundException(
                        "Verification not found with ID: " + verificationId));

        // Check if already processed
        if (verification.getStatus() != VerificationStatus.PENDING) {
            throw new VerificationException.VerificationAlreadyProcessedException(
                    "Verification already processed with status: " + verification.getStatus());
        }

        // Mark as not new for update
        verification.markAsNotNew();

        // Update verification status
        verification.setStatus(VerificationStatus.VERIFIED);
        verification.setVerifiedBy(verifiedBy);
        verification.setVerifiedAt(LocalDateTime.now());

        IdentityVerification saved = verificationRepository.save(verification);

        log.info("Verification approved: verificationId={}", verificationId);
        return saved;
    }

    /**
     * Reject a pending verification.
     * 
     * @param verificationId Verification ID
     * @param reason         Rejection reason (stored in metadata)
     * @return Rejected verification record
     * @throws BusinessException if verification not found or already processed
     */
    @Transactional
    public IdentityVerification rejectVerification(String verificationId, String reason) {
        log.info("Rejecting verification: verificationId={}, reason={}", verificationId, reason);

        IdentityVerification verification = verificationRepository.findById(verificationId)
                .orElseThrow(() -> new VerificationException.VerificationNotFoundException(
                        "Verification not found with ID: " + verificationId));

        // Check if already processed
        if (verification.getStatus() != VerificationStatus.PENDING) {
            throw new VerificationException.VerificationAlreadyProcessedException(
                    "Verification already processed with status: " + verification.getStatus());
        }

        verification.markAsNotNew();

        // Update verification status
        verification.setStatus(VerificationStatus.REJECTED);
        verification.setVerifiedAt(LocalDateTime.now());

        // Store rejection reason in metadata
        String metadata = String.format("{\"rejectionReason\": \"%s\"}", reason);
        verification.setMetadata(metadata);

        IdentityVerification saved = verificationRepository.save(verification);

        log.info("Verification rejected: verificationId={}", verificationId);
        return saved;
    }

    /**
     * Get verification by ID.
     * 
     * @param verificationId Verification ID
     * @return Verification record
     * @throws BusinessException if not found
     */
    @Transactional(readOnly = true)
    public IdentityVerification getVerification(String verificationId) {
        log.debug("Fetching verification: verificationId={}", verificationId);

        return verificationRepository.findById(verificationId)
                .orElseThrow(() -> new VerificationException.VerificationNotFoundException(
                        "Verification not found with ID: " + verificationId));
    }

    /**
     * Get verification status for an entity.
     * 
     * @param entityType       Entity type
     * @param entityId         Entity ID
     * @param verificationType Verification type
     * @return Verification record if exists
     */
    @Transactional(readOnly = true)
    public Optional<IdentityVerification> getVerificationStatus(
            EntityType entityType,
            String entityId,
            VerificationType verificationType) {

        log.debug("Checking verification status for {} {} with type {}",
                entityType, entityId, verificationType);

        return verificationRepository.findByEntityAndType(entityType, entityId, verificationType);
    }

    /**
     * Get KYC status for a customer (backwards compatibility).
     * 
     * @param customerId Customer ID
     * @return KYC verification record if exists
     */
    @Transactional(readOnly = true)
    public Optional<IdentityVerification> getCustomerKYCStatus(String customerId) {
        log.debug("Fetching KYC status for customer: {}", customerId);

        return verificationRepository.findByEntityAndType(
                EntityType.CUSTOMER,
                customerId,
                VerificationType.KYC);
    }

    /**
     * Check if entity has a valid verification.
     * 
     * @param entityType       Entity type
     * @param entityId         Entity ID
     * @param verificationType Verification type
     * @return true if valid verification exists
     */
    @Transactional(readOnly = true)
    public boolean hasValidVerification(
            EntityType entityType,
            String entityId,
            VerificationType verificationType) {

        log.debug("Checking if {} {} has valid {} verification",
                entityType, entityId, verificationType);

        return verificationRepository.hasValidVerification(entityType, entityId, verificationType);
    }

    /**
     * Get all verifications for an entity.
     * 
     * @param entityType Entity type
     * @param entityId   Entity ID
     * @return List of all verifications for the entity
     */
    @Transactional(readOnly = true)
    public List<IdentityVerification> getVerificationHistory(EntityType entityType, String entityId) {
        log.debug("Fetching verification history for {} {}", entityType, entityId);

        List<IdentityVerification> history = verificationRepository.findByEntity(entityType, entityId);

        log.debug("Found {} verifications for {} {}", history.size(), entityType, entityId);
        return history;
    }

    /**
     * Find all verifications by status.
     * 
     * @param status Verification status
     * @return List of verifications with the given status
     */
    @Transactional(readOnly = true)
    public List<IdentityVerification> findByStatus(VerificationStatus status) {
        log.debug("Fetching verifications with status: {}", status);

        List<IdentityVerification> verifications = verificationRepository.findByStatus(status);

        log.debug("Found {} verifications with status {}", verifications.size(), status);
        return verifications;
    }

    /**
     * Find pending verifications by entity type.
     * 
     * @param entityType Entity type
     * @return List of pending verifications for the entity type
     */
    @Transactional(readOnly = true)
    public List<IdentityVerification> findPendingByEntityType(EntityType entityType) {
        log.debug("Fetching pending verifications for entity type: {}", entityType);

        List<IdentityVerification> pending = verificationRepository.findPendingByEntityType(entityType);

        log.debug("Found {} pending verifications for {}", pending.size(), entityType);
        return pending;
    }

    /**
     * Find all expired verifications.
     * 
     * @return List of expired verifications
     */
    @Transactional(readOnly = true)
    public List<IdentityVerification> findExpiredVerifications() {
        log.debug("Fetching expired verifications");

        List<IdentityVerification> expired = verificationRepository.findExpiredVerifications();

        log.debug("Found {} expired verifications", expired.size());
        return expired;
    }

    /**
     * Find verifications expiring soon.
     * 
     * @param days Number of days to look ahead
     * @return List of verifications expiring within the specified days
     */
    @Transactional(readOnly = true)
    public List<IdentityVerification> findExpiringSoon(int days) {
        log.debug("Fetching verifications expiring within {} days", days);

        List<IdentityVerification> expiring = verificationRepository.findExpiringSoon(days);

        log.debug("Found {} verifications expiring within {} days", expiring.size(), days);
        return expiring;
    }

    /**
     * Renew an expired verification.
     * 
     * @param verificationId Verification ID
     * @param newExpiryDate  New expiry date
     * @return Renewed verification
     * @throws BusinessException if verification not found or not expired
     */
    @Transactional
    public IdentityVerification renewExpiredVerification(String verificationId, LocalDateTime newExpiryDate) {
        log.info("Renewing verification: verificationId={}", verificationId);

        IdentityVerification verification = verificationRepository.findById(verificationId)
                .orElseThrow(() -> new VerificationException.VerificationNotFoundException(
                        "Verification not found with ID: " + verificationId));

        // Check if verification is expired
        if (!verification.isExpired() && verification.getStatus() == VerificationStatus.VERIFIED) {
            throw new VerificationException.VerificationNotExpiredException();
        }

        verification.markAsNotNew();

        // Update verification
        verification.setStatus(VerificationStatus.VERIFIED);
        verification.setExpiresAt(newExpiryDate);
        verification.setVerifiedAt(LocalDateTime.now());

        IdentityVerification renewed = verificationRepository.save(verification);

        log.info("Verification renewed: verificationId={}", verificationId);
        return renewed;
    }

    /**
     * Find verified customer KYC records.
     * 
     * @return List of verified customer KYC verifications
     */
    @Transactional(readOnly = true)
    public List<IdentityVerification> findVerifiedCustomerKYC() {
        log.debug("Fetching verified customer KYC records");

        List<IdentityVerification> verified = verificationRepository.findVerifiedCustomerKYC();

        log.debug("Found {} verified customer KYC records", verified.size());
        return verified;
    }

    /**
     * Find verification by document number.
     * 
     * @param documentNumber Document number to search
     * @return Verification record if found
     */
    @Transactional(readOnly = true)
    public Optional<IdentityVerification> findByDocumentNumber(String documentNumber) {
        log.debug("Searching verification by document number");

        return verificationRepository.findByDocumentNumber(documentNumber);
    }

    /**
     * Delete all verifications for an entity.
     * 
     * Note: Use with caution - this will delete all verification history.
     * 
     * @param entityType Entity type
     * @param entityId   Entity ID
     */
    @Transactional
    public void deleteEntityVerifications(EntityType entityType, String entityId) {
        log.warn("Deleting all verifications for {} {}", entityType, entityId);

        verificationRepository.deleteByEntity(entityType, entityId);

        log.info("Deleted all verifications for {} {}", entityType, entityId);
    }
}
