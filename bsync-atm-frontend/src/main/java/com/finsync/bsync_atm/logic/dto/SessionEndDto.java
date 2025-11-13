package com.finsync.bsync_atm.logic.dto;

/**
 * DTOs for Session Management
 */
public class SessionEndDto {
    
    /**
     * Request DTO for ending session.
     * Immutable record with auto-generated constructor, getters, equals, hashCode, toString.
     */
    public static record SessionEndRequest(
        String sessionToken,
        String atmId
    ) {

        
    }
    
    /**
     * Response DTO for session end.
     * Immutable record with auto-generated constructor, getters, equals, hashCode, toString.
     */
    public static record SessionEndResponse(
        String status,
        String message
    ) {}
}
