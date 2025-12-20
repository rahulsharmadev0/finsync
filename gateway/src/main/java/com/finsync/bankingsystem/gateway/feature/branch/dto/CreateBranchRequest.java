package com.finsync.bankingsystem.gateway.feature.branch.dto;

import com.finsync.bankingsystem.gateway.domain.entity.Branch;
import com.finsync.bankingsystem.gateway.domain.entity.Branch.BranchType;
import jakarta.validation.constraints.*;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.LocalDate;

/**
 * Request DTO for creating a new branch.
 * 
 * Contains all required fields and validation rules.
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class CreateBranchRequest {

	@NotBlank(message = "IFSC code is required")
	@Pattern(regexp = "^[A-Z]{4}0[A-Z0-9]{6}$", message = "Invalid IFSC code format")
	private String ifscCode;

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

	@Builder.Default
	@Size(max = 50, message = "Country name must not exceed 50 characters")
	private String country = "India";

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

	@Builder.Default
	private Boolean isActive = Boolean.TRUE;

	/**
	 * Convert CreateBranchRequest DTO to Branch entity.
	 * 
	 * @return Branch entity
	 */
	public Branch toEntity() {
		return Branch.builder()
				.ifscCode(this.ifscCode)
				.branchName(this.branchName)
				.branchType(this.branchType)
				// TODO: Address fields should be saved to Address entity first, then use
				// addressId
				// .addressLine1(this.addressLine1)
				// .addressLine2(this.addressLine2)
				// .city(this.city)
				// .state(this.state)
				// .postalCode(this.postalCode)
				// .country(this.country)
				.managerName(this.managerName)
				.contactPhone(this.contactPhone)
				.contactEmail(this.contactEmail)
				.servicesOffered(this.servicesOffered)
				.workingHours(this.workingHours)
				.establishedDate(this.establishedDate)
				.isActive(this.isActive)
				.build();
	}
}
