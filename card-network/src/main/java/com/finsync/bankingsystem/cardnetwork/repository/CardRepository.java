package com.finsync.bankingsystem.cardnetwork.repository;

import com.finsync.bankingsystem.cardnetwork.model.Card;
import com.finsync.bankingsystem.cardnetwork.model.CardStatus;
import org.springframework.data.jdbc.repository.query.Query;
import org.springframework.data.repository.CrudRepository;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.util.Optional;

/**
 * Repository for Card entity
 */
@Repository
public interface CardRepository extends CrudRepository<Card, String> {
    
    Optional<Card> findByCardNumber(String cardNumber);
    
    @Query("SELECT * FROM cards WHERE card_number = :cardNumber AND is_active = true")
    Optional<Card> findActiveCardByCardNumber(@Param("cardNumber") String cardNumber);
    
    @Query("SELECT * FROM cards WHERE card_number = :cardNumber AND status = :status")
    Optional<Card> findByCardNumberAndStatus(
        @Param("cardNumber") String cardNumber, 
        @Param("status") CardStatus status
    );
    
    @Query("SELECT * FROM cards WHERE issuer_bank_id = :bankId")
    Iterable<Card> findByIssuerBankId(@Param("bankId") String bankId);
}
