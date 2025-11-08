package com.finsync.bankingsystem.cardnetwork.controller;

import com.finsync.bankingsystem.cardnetwork.model.Transaction;
import com.finsync.bankingsystem.cardnetwork.repository.TransactionRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.Optional;

/**
 * REST Controller for Transaction Management
 */
@RestController
@RequestMapping("/api/transactions")
@RequiredArgsConstructor
public class TransactionController {

    private final TransactionRepository transactionRepository;

    @GetMapping
    public ResponseEntity<Iterable<Transaction>> getAllTransactions() {
        return ResponseEntity.ok(transactionRepository.findAll());
    }

    @GetMapping("/{transactionId}")
    public ResponseEntity<Transaction> getTransaction(@PathVariable String transactionId) {
        Optional<Transaction> transaction = transactionRepository.findByTransactionId(transactionId);
        return transaction.map(ResponseEntity::ok)
                         .orElse(ResponseEntity.notFound().build());
    }

    @GetMapping("/card/{cardNumber}")
    public ResponseEntity<Iterable<Transaction>> getTransactionsByCard(
            @PathVariable String cardNumber,
            @RequestParam(defaultValue = "10") int limit) {
        return ResponseEntity.ok(transactionRepository.findRecentByCardNumber(cardNumber, limit));
    }

    @GetMapping("/atm/{atmId}")
    public ResponseEntity<Iterable<Transaction>> getTransactionsByAtm(
            @PathVariable String atmId,
            @RequestParam(defaultValue = "2024-01-01T00:00:00") String from) {
        // In production, parse the date properly
        return ResponseEntity.ok(transactionRepository.findAll());
    }
}
