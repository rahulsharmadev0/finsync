package com.finsync.bankingsystem.gateway.domain.exception;

import com.finsync.bankingsystem.gateway.grpc.atm.BindingStatus;
import lombok.Getter;

/**
 * Exception thrown when ATM binding operations fail.
 * Contains the binding status to provide detailed error information to clients.
 */
@Getter
public class AtmBindingException extends RuntimeException {
    
    private final BindingStatus bindingStatus;
    private final String atmId;
    private final String machineId;
    
    public AtmBindingException(BindingStatus bindingStatus, String atmId, String machineId) {
        super(formatMessage(bindingStatus, atmId, machineId));
        this.bindingStatus = bindingStatus;
        this.atmId = atmId;
        this.machineId = machineId;
    }
    
    public AtmBindingException(BindingStatus bindingStatus, String atmId, String machineId, Throwable cause) {
        super(formatMessage(bindingStatus, atmId, machineId), cause);
        this.bindingStatus = bindingStatus;
        this.atmId = atmId;
        this.machineId = machineId;
    }
    
    private static String formatMessage(BindingStatus status, String atmId, String machineId) {
        return switch (status) {
            case ATM_BOUND_TO_ANOTHER -> 
                String.format("ATM '%s' is already bound to another terminal", atmId);
            case MACHINE_BOUND_TO_ANOTHER -> 
                String.format("Terminal '%s' is already bound to another ATM", machineId);
            case ATM_NOT_FOUND -> 
                String.format("ATM '%s' not found", atmId);
            case ATM_OFFLINE -> 
                String.format("ATM '%s' is offline", atmId);
            case ALREADY_BOUND_SAME_MACHINE -> 
                String.format("ATM '%s' is already bound to terminal '%s' (idempotent)", atmId, machineId);
            default -> 
                String.format("Binding operation failed for ATM '%s' and terminal '%s'", atmId, machineId);
        };
    }
}
