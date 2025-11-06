package com.finsync.bankingsystem.gateway.domain.repository;

import com.finsync.bankingsystem.gateway.domain.model.Customer;
import com.finsync.bankingsystem.gateway.domain.model.Customer.CustomerStatus;
import com.finsync.bankingsystem.gateway.domain.model.Customer.KycStatus;

import java.util.List;
import java.util.Optional;

import org.springframework.data.repository.ListCrudRepository;
import org.springframework.stereotype.Repository;

@Repository
public interface CustomerRepository extends ListCrudRepository<Customer, String> {
    
    Optional<Customer> findByCustomerNumber(String customerNumber);
    
    Optional<Customer> findByEmail(String email);
    
    List<Customer> findByPhone(String phone);
    
    List<Customer> findByKycStatus(KycStatus kycStatus);

    List<Customer> findByCustomerStatus(CustomerStatus customerStatus);
}
