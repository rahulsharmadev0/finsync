package com.finsync.bankingsystem.cardnetwork.controller;

import com.finsync.bankingsystem.cardnetwork.model.Card;
import com.finsync.bankingsystem.cardnetwork.repository.CardRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.Optional;

/**
 * REST Controller for Card Management
 */
@RestController
@RequestMapping("/api/cards")
@RequiredArgsConstructor
public class CardController {

    private final CardRepository cardRepository;

    @GetMapping
    public ResponseEntity<Iterable<Card>> getAllCards() {
        return ResponseEntity.ok(cardRepository.findAll());
    }

    @GetMapping("/{cardNumber}")
    public ResponseEntity<Card> getCard(@PathVariable String cardNumber) {
        Optional<Card> card = cardRepository.findByCardNumber(cardNumber);
        return card.map(ResponseEntity::ok)
                  .orElse(ResponseEntity.notFound().build());
    }

    @GetMapping("/bank/{bankId}")
    public ResponseEntity<Iterable<Card>> getCardsByBank(@PathVariable String bankId) {
        return ResponseEntity.ok(cardRepository.findByIssuerBankId(bankId));
    }

    @PostMapping
    public ResponseEntity<Card> createCard(@RequestBody Card card) {
        Card saved = cardRepository.save(card);
        return ResponseEntity.ok(saved);
    }

    @PutMapping("/{cardId}")
    public ResponseEntity<Card> updateCard(@PathVariable String cardId, @RequestBody Card card) {
        if (!cardRepository.existsById(cardId)) {
            return ResponseEntity.notFound().build();
        }
        card.setCardId(cardId);
        Card updated = cardRepository.save(card);
        return ResponseEntity.ok(updated);
    }

    @DeleteMapping("/{cardId}")
    public ResponseEntity<Void> deleteCard(@PathVariable String cardId) {
        if (!cardRepository.existsById(cardId)) {
            return ResponseEntity.notFound().build();
        }
        cardRepository.deleteById(cardId);
        return ResponseEntity.noContent().build();
    }
}
