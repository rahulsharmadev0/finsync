package com.finsync.bankingsystem.gateway.domain.entity;

import java.math.BigDecimal;
import java.time.LocalDateTime;

import org.springframework.data.annotation.CreatedDate;
import org.springframework.data.annotation.Id;
import org.springframework.data.annotation.LastModifiedDate;
import org.springframework.data.annotation.Transient;
import org.springframework.data.domain.Persistable;
import org.springframework.data.relational.core.mapping.Column;
import org.springframework.data.relational.core.mapping.Table;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

/**
 * Address entity mapped to the `address` table.
 * 
 * Reusable address model for all entities (customers, branches, ATMs, etc.).
 * Supports location services with GPS coordinates.
 * 
 * Fields:
 * - addressId: Primary key (UUID format).
 * - addressLine1: Building/Street address (required).
 * - addressLine2: Additional address details (optional).
 * - city: City name (required).
 * - state: State/Province name (required).
 * - postalCode: PIN/ZIP code (required).
 * - country: Country name (default: India).
 * - latitude: GPS latitude for location services (optional).
 * - longitude: GPS longitude for location services (optional).
 * - isVerified: Whether address has been verified.
 * - createdAt, updatedAt: Audit timestamps.
 * 
 * Usage:
 * - Customer addresses
 * - Branch locations
 * - ATM locations
 * - Future: Employee addresses, business addresses
 * 
 * Uses Spring Data JDBC with Persistable interface for insert/update control.
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
@Table("address")
public class Address implements Persistable<String> {
	
	@Id
	@Column("address_id")
	private String addressId;
	
	@Builder.Default
	@Transient
	private boolean isNew = true;
	
	// Address Components
	@Column("address_line1")
	private String addressLine1;
	
	@Column("address_line2")
	private String addressLine2;
	
	@Column("city")
	private String city;
	
	@Column("state")
	private String state;
	
	@Column("postal_code")
	private String postalCode;
	
	@Column("country")
	@Builder.Default
	private String country = "India";
	
	// GPS Coordinates (for location services)
	@Column("latitude")
	private BigDecimal latitude;
	
	@Column("longitude")
	private BigDecimal longitude;
	
	// Verification Status
	@Column("is_verified")
	@Builder.Default
	private Boolean isVerified = false;
	
	// Auditing
	@CreatedDate
	@Column("created_at")
	private LocalDateTime createdAt;
	
	@LastModifiedDate
	@Column("updated_at")
	private LocalDateTime updatedAt;
	
	// Implement Persistable interface to control insert vs update
	@Override
	public String getId() {
		return addressId;
	}
	
	@Override
	public boolean isNew() {
		return isNew || createdAt == null;
	}
	
	public void markAsNotNew() {
		this.isNew = false;
	}
	
	/**
	 * Get formatted single-line address.
	 * 
	 * @return Comma-separated address string
	 */
	public String getFormattedAddress() {
		StringBuilder sb = new StringBuilder();
		if (addressLine1 != null) sb.append(addressLine1);
		if (addressLine2 != null && !addressLine2.isEmpty()) {
			if (sb.length() > 0) sb.append(", ");
			sb.append(addressLine2);
		}
		if (city != null) {
			if (sb.length() > 0) sb.append(", ");
			sb.append(city);
		}
		if (state != null) {
			if (sb.length() > 0) sb.append(", ");
			sb.append(state);
		}
		if (postalCode != null) {
			if (sb.length() > 0) sb.append(" - ");
			sb.append(postalCode);
		}
		if (country != null && !country.equals("India")) {
			if (sb.length() > 0) sb.append(", ");
			sb.append(country);
		}
		return sb.toString();
	}
	
	/**
	 * Check if GPS coordinates are available.
	 * 
	 * @return true if both latitude and longitude are set
	 */
	public boolean hasGPSCoordinates() {
		return latitude != null && longitude != null;
	}
}
