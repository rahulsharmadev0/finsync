package com.finsync.bankingsystem.gateway.domain.repository;

import com.finsync.bankingsystem.gateway.domain.entity.Transaction;
import com.finsync.bankingsystem.gateway.domain.entity.Transaction.TransactionStatus;
import org.springframework.data.repository.ListCrudRepository;
import org.springframework.stereotype.Repository;

import java.time.LocalDateTime;
import java.util.List;

@Repository
public interface TransactionRepository extends ListCrudRepository<Transaction, String> {
    
    List<Transaction> findBySenderAccountId(String senderAccountId);
    
    List<Transaction> findByReceiverAccountId(String receiverAccountId);
    
    List<Transaction> findByTransactionStatus(TransactionStatus status);
    
    List<Transaction> findBySenderAccountIdAndCreatedAtBetween(
        String senderAccountId, 
        LocalDateTime start, 
        LocalDateTime end
    );
    
    List<Transaction> findTop10BySenderAccountIdOrderByCreatedAtDesc(String senderAccountId);
}
