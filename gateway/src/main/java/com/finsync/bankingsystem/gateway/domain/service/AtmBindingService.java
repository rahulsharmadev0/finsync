package com.finsync.bankingsystem.gateway.domain.service;

import com.finsync.bankingsystem.gateway.domain.entity.Atm;
import com.finsync.bankingsystem.gateway.domain.entity.AtmBinding;
import com.finsync.bankingsystem.gateway.domain.exception.AtmBindingException;
import com.finsync.bankingsystem.gateway.domain.repository.AtmBindingRepository;
import com.finsync.bankingsystem.gateway.domain.repository.AtmRepository;
import com.finsync.bankingsystem.gateway.grpc.atm.BindingStatus;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;

/**
 * Service for managing distributed ATM bindings.
 * Implements the Try-Insert-Verify pattern for race-condition-free binding.
 * 
 * <p>Key concepts:
 * <ul>
 *   <li>ATM Binding: 1:1 relationship between a terminal (machine_id) and an ATM (atm_id)</li>
 *   <li>Race condition handling: MySQL constraints + idempotent insert pattern</li>
 *   <li>Heartbeat: Terminals must send periodic heartbeats to maintain binding</li>
 *   <li>Stale cleanup: Background task removes bindings from crashed terminals</li>
 * </ul>
 */
@Service
@RequiredArgsConstructor
@Slf4j
public class AtmBindingService {
    
    private final AtmBindingRepository atmBindingRepository;
    private final AtmRepository atmRepository;
    
    /**
     * Heartbeat interval in milliseconds (30 seconds)
     */
    public static final long HEARTBEAT_INTERVAL_MS = 30_000;
    
    /**
     * Stale binding threshold - 3x heartbeat interval (90 seconds)
     */
    public static final long STALE_THRESHOLD_MS = 90_000;
    
    /**
     * Cleanup job interval (60 seconds)
     */
    public static final long CLEANUP_INTERVAL_MS = 60_000;
    
    /**
     * Bind an ATM to a terminal using the Try-Insert-Verify pattern.
     * This method is idempotent - calling it multiple times with the same
     * atmId and machineId will return success without creating duplicates.
     * 
     * <p>The pattern:
     * <ol>
     *   <li>Validate ATM exists and is online</li>
     *   <li>Check if machine is already bound to another ATM</li>
     *   <li>Try to insert binding record</li>
     *   <li>On constraint violation, verify who won the race</li>
     *   <li>Return appropriate status based on verification</li>
     * </ol>
     * 
     * @param atmId The ATM to bind
     * @param machineId The terminal's unique identifier
     * @return BindingStatus indicating the result
     * @throws AtmBindingException if binding fails with error status
     */
    @Transactional
    public BindingStatus bindAtm(String atmId, String machineId) {
        log.info("Attempting to bind ATM '{}' to terminal '{}'", atmId, machineId);
        
        // Step 1: Validate ATM exists and is online
        Optional<Atm> atmOpt = atmRepository.findById(atmId);
        if (atmOpt.isEmpty()) {
            log.warn("ATM '{}' not found", atmId);
            throw new AtmBindingException(BindingStatus.ATM_NOT_FOUND, atmId, machineId);
        }
        
        Atm atm = atmOpt.get();
        if (atm.getAtmStatus() != Atm.AtmStatus.ONLINE) {
            log.warn("ATM '{}' is not online (status: {})", atmId, atm.getAtmStatus());
            throw new AtmBindingException(BindingStatus.ATM_OFFLINE, atmId, machineId);
        }
        
        // Step 2: Check if this machine is already bound to another ATM
        Optional<AtmBinding> existingMachineBinding = atmBindingRepository.findByMachineId(machineId);
        if (existingMachineBinding.isPresent()) {
            AtmBinding existing = existingMachineBinding.get();
            if (existing.getAtmId().equals(atmId)) {
                // Idempotent case: same machine already bound to same ATM
                log.info("Terminal '{}' already bound to ATM '{}' (idempotent)", machineId, atmId);
                // Update heartbeat for idempotent call
                existing.setLastHeartbeatAt(LocalDateTime.now());
                atmBindingRepository.save(existing);
                return BindingStatus.ALREADY_BOUND_SAME_MACHINE;
            } else {
                // Machine bound to different ATM
                log.warn("Terminal '{}' already bound to ATM '{}', cannot bind to '{}'", 
                        machineId, existing.getAtmId(), atmId);
                throw new AtmBindingException(BindingStatus.MACHINE_BOUND_TO_ANOTHER, atmId, machineId);
            }
        }
        
        // Step 3: Try to insert new binding
        LocalDateTime now = LocalDateTime.now();
        AtmBinding newBinding = AtmBinding.builder()
                .atmId(atmId)
                .machineId(machineId)
                .bindingStatus(AtmBinding.BindingStatus.BOUND)
                .boundAt(now)
                .lastHeartbeatAt(now)
                .createdAt(now)
                .updatedAt(now)
                .isNew(true)
                .build();
        
        try {
            atmBindingRepository.save(newBinding);
            log.info("Successfully bound ATM '{}' to terminal '{}'", atmId, machineId);
            return BindingStatus.BOUND_SUCCESSFULLY;
            
        } catch (DataIntegrityViolationException e) {
            // Step 4: Constraint violation - verify who won the race
            log.debug("Constraint violation during bind, verifying winner", e);
            return verifyBindingAfterConflict(atmId, machineId);
        }
    }
    
    /**
     * Verify the binding state after a constraint violation during insert.
     * Determines whether this machine won the race or another machine did.
     */
    private BindingStatus verifyBindingAfterConflict(String atmId, String machineId) {
        // Check if our machine actually bound (won the PK race)
        Optional<AtmBinding> atmBinding = atmBindingRepository.findById(atmId);
        if (atmBinding.isPresent()) {
            if (atmBinding.get().getMachineId().equals(machineId)) {
                // We won! This shouldn't normally happen with proper transaction isolation,
                // but handle it for completeness
                log.info("Terminal '{}' already owns binding for ATM '{}' (race won)", machineId, atmId);
                return BindingStatus.ALREADY_BOUND_SAME_MACHINE;
            } else {
                // Another machine has this ATM
                log.warn("ATM '{}' was bound to another terminal during race", atmId);
                throw new AtmBindingException(BindingStatus.ATM_BOUND_TO_ANOTHER, atmId, machineId);
            }
        }
        
        // ATM binding doesn't exist - check if our machine got bound to something else
        Optional<AtmBinding> machineBinding = atmBindingRepository.findByMachineId(machineId);
        if (machineBinding.isPresent()) {
            log.warn("Terminal '{}' was bound to ATM '{}' during race", 
                    machineId, machineBinding.get().getAtmId());
            throw new AtmBindingException(BindingStatus.MACHINE_BOUND_TO_ANOTHER, atmId, machineId);
        }
        
        // Unexpected state - neither constraint caused the violation
        log.error("Unexpected state during binding verification for ATM '{}', machine '{}'", atmId, machineId);
        throw new AtmBindingException(BindingStatus.BINDING_STATUS_UNSPECIFIED, atmId, machineId);
    }
    
    /**
     * Unbind an ATM from a terminal.
     * Only the terminal that owns the binding can unbind it.
     * 
     * @param atmId The ATM to unbind
     * @param machineId The terminal requesting unbind
     * @return true if unbind was successful, false if no binding existed
     */
    @Transactional
    public boolean unbindAtm(String atmId, String machineId) {
        log.info("Attempting to unbind ATM '{}' from terminal '{}'", atmId, machineId);
        
        int deleted = atmBindingRepository.deleteByAtmIdAndMachineId(atmId, machineId);
        if (deleted > 0) {
            log.info("Successfully unbound ATM '{}' from terminal '{}'", atmId, machineId);
            return true;
        } else {
            log.debug("No binding found for ATM '{}' and terminal '{}' to unbind", atmId, machineId);
            return false;
        }
    }
    
    /**
     * Update heartbeat for an active binding.
     * Terminals must call this periodically to maintain their binding.
     * 
     * @param atmId The bound ATM
     * @param machineId The terminal's identifier
     * @return true if heartbeat was recorded, false if no active binding exists
     */
    @Transactional
    public boolean heartbeat(String atmId, String machineId) {
        log.debug("Recording heartbeat for ATM '{}' from terminal '{}'", atmId, machineId);
        
        int updated = atmBindingRepository.updateHeartbeat(atmId, machineId, LocalDateTime.now());
        if (updated > 0) {
            log.debug("Heartbeat recorded for ATM '{}', terminal '{}'", atmId, machineId);
            return true;
        } else {
            log.warn("Heartbeat failed - no active binding for ATM '{}', terminal '{}'", atmId, machineId);
            return false;
        }
    }
    
    /**
     * Check if an ATM is currently bound.
     * 
     * @param atmId The ATM to check
     * @return Optional containing the binding if ATM is bound
     */
    @Transactional(readOnly = true)
    public Optional<AtmBinding> getBinding(String atmId) {
        return atmBindingRepository.findById(atmId);
    }

    /**
     * Check if a specific terminal has a valid binding to a specific ATM.
     * 
     * @param atmId The ATM to check
     * @param machineId The terminal to verify
     * @return true if the terminal has an active binding to the ATM
     */
    @Transactional(readOnly = true)
    public boolean isValidBinding(String atmId, String machineId) {
        Optional<AtmBinding> binding = atmBindingRepository.findById(atmId);
        if (binding.isEmpty()) {
            return false;
        }
        return binding.get().getMachineId().equals(machineId);
    }
    
    /**
     * Check if a terminal is currently bound to any ATM.
     * 
     * @param machineId The terminal to check
     * @return Optional containing the binding if terminal is bound
     */
    @Transactional(readOnly = true)
    public Optional<AtmBinding> getBindingByMachine(String machineId) {
        return atmBindingRepository.findByMachineId(machineId);
    }
    
    /**
     * Scheduled task to clean up stale bindings.
     * Runs every 60 seconds to remove bindings from terminals that
     * haven't sent heartbeats within the threshold period.
     * 
     * <p>This handles cases where:
     * <ul>
     *   <li>Terminal application crashed</li>
     *   <li>Network failure prevented graceful unbind</li>
     *   <li>Terminal was force-killed</li>
     * </ul>
     */
    @Scheduled(fixedRate = CLEANUP_INTERVAL_MS)
    @Transactional
    public void cleanupStaleBindings() {
        LocalDateTime threshold = LocalDateTime.now().minusSeconds(STALE_THRESHOLD_MS / 1000);
        List<AtmBinding> staleBindings = atmBindingRepository.findStaleBindings(threshold);
        
        if (!staleBindings.isEmpty()) {
            log.info("Found {} stale bindings to clean up", staleBindings.size());
            for (AtmBinding binding : staleBindings) {
                log.info("Removing stale binding: ATM '{}', terminal '{}', last heartbeat: {}", 
                        binding.getAtmId(), binding.getMachineId(), binding.getLastHeartbeatAt());
                atmBindingRepository.delete(binding);
            }
            log.info("Cleaned up {} stale bindings", staleBindings.size());
        }
    }
}
