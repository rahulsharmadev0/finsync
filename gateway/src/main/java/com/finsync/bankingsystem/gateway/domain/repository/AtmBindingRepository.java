package com.finsync.bankingsystem.gateway.domain.repository;

import com.finsync.bankingsystem.gateway.domain.entity.AtmBinding;
import org.springframework.data.jdbc.repository.query.Modifying;
import org.springframework.data.jdbc.repository.query.Query;
import org.springframework.data.repository.ListCrudRepository;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;

/**
 * Repository for ATM Binding operations.
 * Provides methods to manage distributed terminal-to-ATM bindings.
 */
@Repository
public interface AtmBindingRepository extends ListCrudRepository<AtmBinding, String> {
    
    /**
     * Find binding by machine ID.
     * Used to check if a terminal is already bound to any ATM.
     * 
     * @param machineId The terminal's unique identifier
     * @return Optional containing the binding if found
     */
    Optional<AtmBinding> findByMachineId(String machineId);
    
    /**
     * Find binding by ATM ID and status.
     * Used to check if an ATM has an active binding.
     * 
     * @param atmId The ATM identifier
     * @param bindingStatus The binding status to filter by
     * @return Optional containing the binding if found
     */
    Optional<AtmBinding> findByAtmIdAndBindingStatus(String atmId, AtmBinding.BindingStatus bindingStatus);
    
    /**
     * Find all stale bindings (no heartbeat for longer than threshold).
     * Used by scheduled cleanup task to remove bindings from crashed terminals.
     * 
     * @param threshold Timestamp threshold - bindings older than this are stale
     * @return List of stale bindings
     */
    @Query("SELECT * FROM atm_binding WHERE binding_status = 'BOUND' AND last_heartbeat_at < :threshold")
    List<AtmBinding> findStaleBindings(@Param("threshold") LocalDateTime threshold);
    
    /**
     * Delete binding by ATM ID and machine ID.
     * Ensures only the correct terminal can unbind.
     * 
     * @param atmId The ATM identifier
     * @param machineId The terminal's unique identifier
     * @return Number of rows deleted (0 or 1)
     */
    @Modifying
    @Query("DELETE FROM atm_binding WHERE atm_id = :atmId AND machine_id = :machineId")
    int deleteByAtmIdAndMachineId(@Param("atmId") String atmId, @Param("machineId") String machineId);
    
    /**
     * Update heartbeat timestamp for a binding.
     * 
     * @param atmId The ATM identifier
     * @param machineId The terminal's unique identifier
     * @param heartbeatAt The new heartbeat timestamp
     * @return Number of rows updated (0 or 1)
     */
    @Modifying
    @Query("UPDATE atm_binding SET last_heartbeat_at = :heartbeatAt, updated_at = :heartbeatAt " +
           "WHERE atm_id = :atmId AND machine_id = :machineId AND binding_status = 'BOUND'")
    int updateHeartbeat(@Param("atmId") String atmId, 
                        @Param("machineId") String machineId, 
                        @Param("heartbeatAt") LocalDateTime heartbeatAt);
}
