package com.finsync.bankingsystem.gateway.domain.repository;

import org.springframework.data.repository.ListCrudRepository;
import org.springframework.stereotype.Repository;

import com.finsync.bankingsystem.gateway.domain.entity.Account;

import java.math.BigDecimal;
import java.util.List;
import java.util.Optional;

@Repository
public interface AccountRepository  extends ListCrudRepository<Account, String> {
    
    List<Account> findByCustomerId(String customerId);
    
    Optional<Account> findByAccountNumber(String accountNumber);
    
    List<Account> findByBalanceGreaterThanEqual(BigDecimal amount);

}
