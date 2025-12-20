package com.finsync.bankingsystem.gateway.feature.branch.dto;

import com.finsync.bankingsystem.gateway.domain.entity.Branch;
import com.fasterxml.jackson.annotation.JsonFormat;
import com.fasterxml.jackson.annotation.JsonInclude;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.LocalDate;
import java.time.LocalDateTime;

/**
 * Response DTO for Branch entity.
 * 
 * Used to return branch information to clients.
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
@JsonInclude(JsonInclude.Include.NON_NULL)
public class BranchResponse {

	private String branchId;

	private String ifscCode;

	private String branchName;

	private String branchType;

	private String addressLine1;

	private String addressLine2;

	private String city;

	private String state;

	private String postalCode;

	private String country;

	private String managerName;

	private String contactPhone;

	private String contactEmail;

	private String servicesOffered;

	private String workingHours;

	@JsonFormat(pattern = "yyyy-MM-dd")
	private LocalDate establishedDate;

	private Boolean isActive;

	@JsonFormat(pattern = "yyyy-MM-dd'T'HH:mm:ss")
	private LocalDateTime createdAt;

	@JsonFormat(pattern = "yyyy-MM-dd'T'HH:mm:ss")
	private LocalDateTime updatedAt;

	/**
	 * Convert Branch entity to BranchResponse DTO.
	 * 
	 * @param branch The branch entity
	 * @return BranchResponse DTO
	 */
	public static BranchResponse fromEntity(Branch branch) {
		if (branch == null) {
			return null;
		}

		return BranchResponse.builder()
				.branchId(branch.getBranchId())
				.ifscCode(branch.getIfscCode())
				.branchName(branch.getBranchName())
				.branchType(branch.getBranchType() != null ? branch.getBranchType().name() : null)
				// TODO: Address fields moved to Address entity - need to fetch via addressId
				// .addressLine1(branch.getAddressLine1())
				// .addressLine2(branch.getAddressLine2())
				// .city(branch.getCity())
				// .state(branch.getState())
				// .postalCode(branch.getPostalCode())
				// .country(branch.getCountry())
				.managerName(branch.getManagerName())
				.contactPhone(branch.getContactPhone())
				.contactEmail(branch.getContactEmail())
				.servicesOffered(branch.getServicesOffered())
				.workingHours(branch.getWorkingHours())
				.establishedDate(branch.getEstablishedDate())
				.isActive(branch.getIsActive())
				.createdAt(branch.getCreatedAt())
				.updatedAt(branch.getUpdatedAt())
				.build();
	}
}
