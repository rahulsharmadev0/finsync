package com.finsync.bankingsystem.gateway.feature.branch.dto;

import com.finsync.bankingsystem.gateway.domain.entity.Branch.BranchType;
import jakarta.validation.constraints.*;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.LocalDate;

/**
 * Request DTO for updating an existing branch.
 * 
 * Contains updatable fields with validation rules.
 * IFSC code cannot be updated.
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class UpdateBranchRequest {
	
	@NotBlank(message = "Branch name is required")
	@Size(min = 3, max = 100, message = "Branch name must be between 3 and 100 characters")
	private String branchName;
	
	@NotNull(message = "Branch type is required")
	private BranchType branchType;
	
	@NotBlank(message = "Address line 1 is required")
	@Size(max = 200, message = "Address line 1 must not exceed 200 characters")
	private String addressLine1;
	
	@Size(max = 200, message = "Address line 2 must not exceed 200 characters")
	private String addressLine2;
	
	@NotBlank(message = "City is required")
	@Size(min = 2, max = 50, message = "City name must be between 2 and 50 characters")
	private String city;
	
	@NotBlank(message = "State is required")
	@Size(min = 2, max = 50, message = "State name must be between 2 and 50 characters")
	private String state;
	
	@NotBlank(message = "Postal code is required")
	@Pattern(regexp = "^[0-9]{6}$", message = "Invalid pincode format. Must be 6 digits")
	private String postalCode;
	
	@Size(max = 50, message = "Country name must not exceed 50 characters")
	private String country;
	
	@Size(max = 100, message = "Manager name must not exceed 100 characters")
	private String managerName;
	
	@Pattern(regexp = "^[+]?[0-9]{10,15}$", message = "Invalid phone number format")
	private String contactPhone;
	
	@Email(message = "Invalid email format")
	@Size(max = 100, message = "Email must not exceed 100 characters")
	private String contactEmail;
	
	@Size(max = 500, message = "Services offered must not exceed 500 characters")
	private String servicesOffered;
	
	@Size(max = 100, message = "Working hours must not exceed 100 characters")
	private String workingHours;
	
	@PastOrPresent(message = "Established date cannot be in the future")
	private LocalDate establishedDate;
}
