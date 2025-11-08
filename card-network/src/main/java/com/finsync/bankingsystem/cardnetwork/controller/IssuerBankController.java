package com.finsync.bankingsystem.cardnetwork.controller;

import com.finsync.bankingsystem.cardnetwork.model.IssuerBank;
import com.finsync.bankingsystem.cardnetwork.repository.IssuerBankRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.Optional;

/**
 * REST Controller for Issuer Bank Management
 */
@RestController
@RequestMapping("/api/banks")
@RequiredArgsConstructor
public class IssuerBankController {

    private final IssuerBankRepository issuerBankRepository;

    @GetMapping
    public ResponseEntity<Iterable<IssuerBank>> getAllBanks() {
        return ResponseEntity.ok(issuerBankRepository.findAll());
    }

    @GetMapping("/active")
    public ResponseEntity<Iterable<IssuerBank>> getActiveBanks() {
        return ResponseEntity.ok(issuerBankRepository.findAllActive());
    }

    @GetMapping("/{bankId}")
    public ResponseEntity<IssuerBank> getBank(@PathVariable String bankId) {
        Optional<IssuerBank> bank = issuerBankRepository.findByBankId(bankId);
        return bank.map(ResponseEntity::ok)
                  .orElse(ResponseEntity.notFound().build());
    }

    @GetMapping("/code/{bankCode}")
    public ResponseEntity<IssuerBank> getBankByCode(@PathVariable String bankCode) {
        Optional<IssuerBank> bank = issuerBankRepository.findByBankCode(bankCode);
        return bank.map(ResponseEntity::ok)
                  .orElse(ResponseEntity.notFound().build());
    }

    @PostMapping
    public ResponseEntity<IssuerBank> createBank(@RequestBody IssuerBank bank) {
        IssuerBank saved = issuerBankRepository.save(bank);
        return ResponseEntity.ok(saved);
    }

    @PutMapping("/{id}")
    public ResponseEntity<IssuerBank> updateBank(@PathVariable Long id, @RequestBody IssuerBank bank) {
        if (!issuerBankRepository.existsById(id)) {
            return ResponseEntity.notFound().build();
        }
        bank.setId(id);
        IssuerBank updated = issuerBankRepository.save(bank);
        return ResponseEntity.ok(updated);
    }

    @DeleteMapping("/{id}")
    public ResponseEntity<Void> deleteBank(@PathVariable Long id) {
        if (!issuerBankRepository.existsById(id)) {
            return ResponseEntity.notFound().build();
        }
        issuerBankRepository.deleteById(id);
        return ResponseEntity.noContent().build();
    }
}
