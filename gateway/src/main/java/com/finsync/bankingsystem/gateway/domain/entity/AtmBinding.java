package com.finsync.bankingsystem.gateway.domain.entity;

import lombok.*;
import org.springframework.data.annotation.*;
import org.springframework.data.domain.Persistable;
import org.springframework.data.relational.core.mapping.*;

import java.time.LocalDateTime;

/**
 * ATM Binding entity for distributed terminal locking.
 * 
 * Enforces 1:1 relationship between Physical Terminal (machine_id) and 
 * Logical ATM Entity (atm_id) using database-level constraints:
 * - PRIMARY KEY (atm_id): One ATM can only have one binding
 * - UNIQUE (machine_id): One machine can only bind to one ATM
 * 
 * Uses Spring Data JDBC with Persistable interface for insert/update control.
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
@Table("atm_binding")
public class AtmBinding implements Persistable<String> {
    
    /**
     * ATM ID - Primary Key.
     * Ensures one ATM can only be bound to one terminal at a time.
     */
    @Id
    @Column("atm_id")
    private String atmId;
    
    /**
     * Machine ID - Unique constraint.
     * Ensures one terminal can only be bound to one ATM at a time.
     * This should be a persistent UUID generated once per physical terminal.
     */
    @Column("machine_id")
    private String machineId;
    
    /**
     * Binding status - BOUND or UNBOUND.
     */
    @Column("binding_status")
    @Builder.Default
    private BindingStatus bindingStatus = BindingStatus.BOUND;
    
    /**
     * Timestamp when the binding was created.
     */
    @Column("bound_at")
    private LocalDateTime boundAt;
    
    /**
     * Last heartbeat timestamp from the terminal.
     * Used to detect stale bindings (crashed terminals).
     */
    @Column("last_heartbeat_at")
    private LocalDateTime lastHeartbeatAt;
    
    /**
     * Record creation timestamp.
     */
    @CreatedDate
    @Column("created_at")
    private LocalDateTime createdAt;
    
    /**
     * Record update timestamp.
     */
    @LastModifiedDate
    @Column("updated_at")
    private LocalDateTime updatedAt;
    
    /**
     * Transient flag for Persistable interface.
     * Controls whether save() performs INSERT or UPDATE.
     */
    @Builder.Default
    @Transient
    private boolean isNew = true;
    
    /**
     * Binding status enum matching database ENUM.
     */
    public enum BindingStatus {
        BOUND, UNBOUND
    }
    
    /**
     * Get the entity ID (atm_id).
     */
    @Override
    public String getId() {
        return atmId;
    }
    
    /**
     * Check if this is a new entity (for INSERT vs UPDATE).
     */
    @Override
    public boolean isNew() {
        return isNew || createdAt == null;
    }
    
    /**
     * Mark entity as persisted (for subsequent updates).
     */
    public void markPersisted() {
        this.isNew = false;
    }
}
