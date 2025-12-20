package com.finsync.bankingsystem.gateway.domain.repository;

import com.finsync.bankingsystem.gateway.domain.entity.Card;
import com.finsync.bankingsystem.gateway.domain.entity.Card.CardStatus;
import org.springframework.data.repository.ListCrudRepository;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;

@Repository
public interface CardRepository extends ListCrudRepository<Card, String> {
    
    Optional<Card> findByCardNumber(String cardNumber);
    
    List<Card> findByAccountId(String accountId);
    
    List<Card> findByCardStatus(CardStatus cardStatus);
    
    Optional<Card> findByCardNumberAndCardStatus(String cardNumber, CardStatus cardStatus);
}
