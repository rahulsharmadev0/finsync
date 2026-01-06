package com.finsync.bankingsystem.cardnetwork.repository;

import com.finsync.bankingsystem.cardnetwork.model.IssuerBank;
import org.springframework.data.jdbc.repository.query.Query;
import org.springframework.data.repository.CrudRepository;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.util.Optional;

/**
 * Repository for IssuerBank entity
 */
@Repository
public interface IssuerBankRepository extends CrudRepository<IssuerBank, String> {
    
    Optional<IssuerBank> findByBankId(String bankId);
    
    Optional<IssuerBank> findByBankCode(String bankCode);
    
    @Query("SELECT * FROM issuer_banks WHERE is_active = true")
    Iterable<IssuerBank> findAllActive();
    
    @Query("SELECT * FROM issuer_banks WHERE bank_id = :bankId AND is_active = true")
    Optional<IssuerBank> findActiveBankById(@Param("bankId") String bankId);
    
    @Query("SELECT * FROM issuer_banks WHERE bank_code = :bankCode AND is_active = true")
    Optional<IssuerBank> findActiveBankByBankCode(@Param("bankCode") String bankCode);
    
    /**
     * Find issuer bank by IFSC code (extracts bank code from IFSC)
     * IFSC format: AAAA0BBBBBB where AAAA is the bank code
     * Example: FINS0000001 -> Bank code: FINS
     */
    @Query("SELECT * FROM issuer_banks WHERE bank_code = SUBSTRING(:ifscCode, 1, 4) AND is_active = true")
    Optional<IssuerBank> findActiveBankByIfscCode(@Param("ifscCode") String ifscCode);
}
