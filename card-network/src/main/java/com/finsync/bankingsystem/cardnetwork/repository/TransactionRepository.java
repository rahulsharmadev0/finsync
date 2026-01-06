package com.finsync.bankingsystem.cardnetwork.repository;

import com.finsync.bankingsystem.cardnetwork.model.Transaction;
import com.finsync.bankingsystem.cardnetwork.model.TransactionStatus;
import org.springframework.data.jdbc.repository.query.Query;
import org.springframework.data.repository.CrudRepository;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.time.LocalDateTime;
import java.util.Optional;

/**
 * Repository for Transaction entity
 */
@Repository
public interface TransactionRepository extends CrudRepository<Transaction, String> {
    
    Optional<Transaction> findByTransactionId(String transactionId);
    
    Optional<Transaction> findByRequestId(String requestId);
    
    @Query("SELECT * FROM transactions WHERE card_number = :cardNumber ORDER BY created_at DESC LIMIT :limit")
    Iterable<Transaction> findRecentByCardNumber(
        @Param("cardNumber") String cardNumber,
        @Param("limit") int limit
    );
    
    @Query("SELECT * FROM transactions WHERE status = :status AND created_at < :before")
    Iterable<Transaction> findByStatusAndCreatedAtBefore(
        @Param("status") TransactionStatus status,
        @Param("before") LocalDateTime before
    );
    
    @Query("SELECT * FROM transactions WHERE atm_id = :atmId AND created_at >= :from")
    Iterable<Transaction> findByAtmIdAndCreatedAtAfter(
        @Param("atmId") String atmId,
        @Param("from") LocalDateTime from
    );
}
