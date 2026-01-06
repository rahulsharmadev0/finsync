package com.finsync.bankingsystem.gateway.domain.repository;

import com.finsync.bankingsystem.gateway.domain.entity.Atm;
import com.finsync.bankingsystem.gateway.domain.entity.Atm.AtmStatus;
import org.springframework.data.repository.ListCrudRepository;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;

@Repository
public interface AtmRepository extends ListCrudRepository<Atm, String> {
    
    List<Atm> findByAtmStatus(AtmStatus atmStatus);
    
    Optional<Atm> findByAtmIdAndAtmStatus(String atmId, AtmStatus atmStatus);
}
