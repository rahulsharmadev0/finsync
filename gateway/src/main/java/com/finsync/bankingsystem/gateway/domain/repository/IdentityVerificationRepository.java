package com.finsync.bankingsystem.gateway.domain.repository;

import com.finsync.bankingsystem.gateway.domain.entity.IdentityVerification;
import com.finsync.bankingsystem.gateway.domain.entity.IdentityVerification.EntityType;
import com.finsync.bankingsystem.gateway.domain.entity.IdentityVerification.VerificationStatus;
import com.finsync.bankingsystem.gateway.domain.entity.IdentityVerification.VerificationType;

import java.util.List;
import java.util.Optional;

import org.springframework.data.jdbc.repository.query.Query;
import org.springframework.data.repository.ListCrudRepository;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

/**
 * Repository interface for IdentityVerification entity operations.
 * 
 * Provides CRUD operations and custom queries for identity verification management.
 * Supports polymorphic queries across different entity types and verification types.
 */
@Repository
public interface IdentityVerificationRepository extends ListCrudRepository<IdentityVerification, String> {
	
	/**
	 * Find all verifications for a specific entity.
	 * 
	 * @param entityType Type of entity (CUSTOMER, EMPLOYEE, BUSINESS)
	 * @param entityId Entity identifier
	 * @return List of all verifications for the entity
	 */
	@Query("SELECT * FROM identity_verification WHERE entity_type = :entityType AND entity_id = :entityId")
	List<IdentityVerification> findByEntity(@Param("entityType") EntityType entityType, 
	                                          @Param("entityId") String entityId);
	
	/**
	 * Find verification by entity and verification type.
	 * Respects unique constraint on (entity_type, entity_id, verification_type).
	 * 
	 * @param entityType Type of entity
	 * @param entityId Entity identifier
	 * @param verificationType Type of verification
	 * @return Optional verification record
	 */
	@Query("SELECT * FROM identity_verification WHERE entity_type = :entityType AND entity_id = :entityId AND verification_type = :verificationType")
	Optional<IdentityVerification> findByEntityAndType(@Param("entityType") EntityType entityType,
	                                                     @Param("entityId") String entityId,
	                                                     @Param("verificationType") VerificationType verificationType);
	
	/**
	 * Find all verifications by status.
	 * 
	 * @param status Verification status
	 * @return List of verifications with the specified status
	 */
	@Query("SELECT * FROM identity_verification WHERE status = :status")
	List<IdentityVerification> findByStatus(@Param("status") VerificationStatus status);
	
	/**
	 * Find all pending verifications for a specific entity type.
	 * 
	 * @param entityType Type of entity
	 * @return List of pending verifications
	 */
	@Query("SELECT * FROM identity_verification WHERE entity_type = :entityType AND status = 'PENDING'")
	List<IdentityVerification> findPendingByEntityType(@Param("entityType") EntityType entityType);
	
	/**
	 * Find expired verifications that need renewal.
	 * 
	 * @return List of expired verifications
	 */
	@Query("SELECT * FROM identity_verification WHERE expires_at < NOW() AND status = 'VERIFIED'")
	List<IdentityVerification> findExpiredVerifications();
	
	/**
	 * Find verifications expiring soon (within specified days).
	 * 
	 * @param days Number of days to check ahead
	 * @return List of verifications expiring soon
	 */
	@Query("SELECT * FROM identity_verification WHERE status = 'VERIFIED' AND expires_at IS NOT NULL AND expires_at BETWEEN NOW() AND DATE_ADD(NOW(), INTERVAL :days DAY)")
	List<IdentityVerification> findExpiringSoon(@Param("days") int days);
	
	/**
	 * Find all verified KYC records for customers.
	 * 
	 * @return List of verified KYC verifications for customers
	 */
	@Query("SELECT * FROM identity_verification WHERE entity_type = 'CUSTOMER' AND verification_type = 'KYC' AND status = 'VERIFIED'")
	List<IdentityVerification> findVerifiedCustomerKYC();
	
	/**
	 * Check if entity has valid verification of specific type.
	 * 
	 * @param entityType Type of entity
	 * @param entityId Entity identifier
	 * @param verificationType Type of verification
	 * @return true if valid verification exists
	 */
	@Query("SELECT COUNT(*) > 0 FROM identity_verification WHERE entity_type = :entityType AND entity_id = :entityId AND verification_type = :verificationType AND status = 'VERIFIED' AND (expires_at IS NULL OR expires_at > NOW())")
	boolean hasValidVerification(@Param("entityType") EntityType entityType,
	                              @Param("entityId") String entityId,
	                              @Param("verificationType") VerificationType verificationType);
	
	/**
	 * Find verifications by document type.
	 * 
	 * @param documentType Document type (AADHAAR, PAN, etc.)
	 * @return List of verifications using the specified document type
	 */
	@Query("SELECT * FROM identity_verification WHERE document_type = :documentType")
	List<IdentityVerification> findByDocumentType(@Param("documentType") String documentType);
	
	/**
	 * Find verification by document number (must be exact match).
	 * 
	 * @param documentNumber Document identification number
	 * @return Optional verification with the document number
	 */
	@Query("SELECT * FROM identity_verification WHERE document_number = :documentNumber")
	Optional<IdentityVerification> findByDocumentNumber(@Param("documentNumber") String documentNumber);
	
	/**
	 * Delete all verifications for a specific entity.
	 * Used during entity deletion for cleanup.
	 * 
	 * @param entityType Type of entity
	 * @param entityId Entity identifier
	 */
	@Query("DELETE FROM identity_verification WHERE entity_type = :entityType AND entity_id = :entityId")
	void deleteByEntity(@Param("entityType") EntityType entityType, @Param("entityId") String entityId);
}
