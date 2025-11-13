package com.finsync.bsync_atm.logic.dto;

/**
 * Error Response DTO.
 * Immutable record with auto-generated constructor, getters, equals, hashCode, toString.
 */
public record ErrorResponse(
    String error,
    String message
) {}
