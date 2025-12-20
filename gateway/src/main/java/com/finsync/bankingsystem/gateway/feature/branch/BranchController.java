package com.finsync.bankingsystem.gateway.feature.branch;

import com.finsync.bankingsystem.gateway.domain.entity.Branch;
import com.finsync.bankingsystem.gateway.domain.entity.Branch.BranchType;
import com.finsync.bankingsystem.gateway.feature.branch.dto.BranchResponse;
import com.finsync.bankingsystem.gateway.feature.branch.dto.CreateBranchRequest;
import com.finsync.bankingsystem.gateway.feature.branch.dto.UpdateBranchRequest;
import com.finsync.bankingsystem.gateway.feature.branch.BranchService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.stream.Collectors;

/**
 * REST Controller for branch management operations.
 * 
 * Provides endpoints for CRUD operations on branches.
 */
@Slf4j
@RestController
@RequestMapping("/api/branches")
@RequiredArgsConstructor
public class BranchController {

	private final BranchService branchService;

	/**
	 * Get all branches.
	 * 
	 * @param activeOnly Optional filter to get only active branches
	 * @return List of branches
	 */
	@GetMapping
	public ResponseEntity<List<BranchResponse>> getAllBranches(
			@RequestParam(required = false, defaultValue = "false") Boolean activeOnly) {
		log.info("GET /api/branches - Fetching all branches (activeOnly: {})", activeOnly);

		List<Branch> branches = activeOnly
				? branchService.getActiveBranches()
				: branchService.getAllBranches();

		List<BranchResponse> response = branches.stream()
				.map(BranchResponse::fromEntity)
				.collect(Collectors.toList());

		log.info("Returning {} branches", response.size());
		return ResponseEntity.ok(response);
	}

	/**
	 * Get branch by IFSC code.
	 * 
	 * @param ifscCode The IFSC code
	 * @return Branch details
	 */
	@GetMapping("/{ifscCode}")
	public ResponseEntity<BranchResponse> getBranchByIfsc(@PathVariable String ifscCode) {
		log.info("GET /api/branches/{} - Fetching branch details", ifscCode);

		Branch branch = branchService.getBranchByIfscCode(ifscCode);
		BranchResponse response = BranchResponse.fromEntity(branch);

		return ResponseEntity.ok(response);
	}

	/**
	 * Search branches by city.
	 * 
	 * @param city       The city name
	 * @param activeOnly Optional filter to get only active branches
	 * @return List of branches in the city
	 */
	@GetMapping("/search")
	public ResponseEntity<List<BranchResponse>> searchBranches(
			@RequestParam(required = false) String city,
			@RequestParam(required = false) String state,
			@RequestParam(required = false) BranchType branchType,
			@RequestParam(required = false, defaultValue = "false") Boolean activeOnly) {
		log.info("GET /api/branches/search - city: {}, state: {}, type: {}, activeOnly: {}",
				city, state, branchType, activeOnly);

		List<Branch> branches;

		// Priority: city > state > branchType > all
		if (city != null && !city.isEmpty()) {
			branches = activeOnly
					? branchService.searchActiveBranchesByCity(city)
					: branchService.searchBranchesByCity(city);
		} else if (state != null && !state.isEmpty()) {
			branches = branchService.searchBranchesByState(state);
		} else if (branchType != null) {
			branches = branchService.getBranchesByType(branchType);
		} else {
			branches = activeOnly
					? branchService.getActiveBranches()
					: branchService.getAllBranches();
		}

		List<BranchResponse> response = branches.stream()
				.map(BranchResponse::fromEntity)
				.collect(Collectors.toList());

		log.info("Search returned {} branches", response.size());
		return ResponseEntity.ok(response);
	}

	/**
	 * Create a new branch.
	 * 
	 * @param request The branch creation request
	 * @return Created branch
	 */
	@PostMapping
	public ResponseEntity<BranchResponse> createBranch(@Valid @RequestBody CreateBranchRequest request) {
		log.info("POST /api/branches - Creating new branch with IFSC: {}", request.getIfscCode());

		Branch branch = request.toEntity();
		Branch createdBranch = branchService.createBranch(branch);
		BranchResponse response = BranchResponse.fromEntity(createdBranch);

		log.info("Branch created successfully: {}", createdBranch.getBranchId());
		return ResponseEntity.status(HttpStatus.CREATED).body(response);
	}

	/**
	 * Update an existing branch.
	 * 
	 * @param ifscCode The IFSC code of the branch to update
	 * @param request  The branch update request
	 * @return Updated branch
	 */
	@PutMapping("/{ifscCode}")
	public ResponseEntity<BranchResponse> updateBranch(
			@PathVariable String ifscCode,
			@Valid @RequestBody UpdateBranchRequest request) {
		log.info("PUT /api/branches/{} - Updating branch", ifscCode);

		// TODO: This needs to be refactored to update Address entity separately
		Branch updateData = Branch.builder()
				.branchName(request.getBranchName())
				.branchType(request.getBranchType())
				// TODO: Update Address entity via AddressService
				// .addressLine1(request.getAddressLine1())
				// .addressLine2(request.getAddressLine2())
				// .city(request.getCity())
				// .state(request.getState())
				// .postalCode(request.getPostalCode())
				// .country(request.getCountry())
				.managerName(request.getManagerName())
				.contactPhone(request.getContactPhone())
				.contactEmail(request.getContactEmail())
				.servicesOffered(request.getServicesOffered())
				.workingHours(request.getWorkingHours())
				.establishedDate(request.getEstablishedDate())
				.build();

		Branch updatedBranch = branchService.updateBranch(ifscCode, updateData);
		BranchResponse response = BranchResponse.fromEntity(updatedBranch);

		log.info("Branch updated successfully: {}", updatedBranch.getBranchId());
		return ResponseEntity.ok(response);
	}

	/**
	 * Activate a branch.
	 * 
	 * @param ifscCode The IFSC code of the branch
	 * @return Activated branch
	 */
	@PatchMapping("/{ifscCode}/activate")
	public ResponseEntity<BranchResponse> activateBranch(@PathVariable String ifscCode) {
		log.info("PATCH /api/branches/{}/activate - Activating branch", ifscCode);

		Branch branch = branchService.activateBranch(ifscCode);
		BranchResponse response = BranchResponse.fromEntity(branch);

		log.info("Branch activated successfully: {}", branch.getBranchId());
		return ResponseEntity.ok(response);
	}

	/**
	 * Deactivate a branch.
	 * 
	 * @param ifscCode The IFSC code of the branch
	 * @return Deactivated branch
	 */
	@PatchMapping("/{ifscCode}/deactivate")
	public ResponseEntity<BranchResponse> deactivateBranch(@PathVariable String ifscCode) {
		log.info("PATCH /api/branches/{}/deactivate - Deactivating branch", ifscCode);

		Branch branch = branchService.deactivateBranch(ifscCode);
		BranchResponse response = BranchResponse.fromEntity(branch);

		log.info("Branch deactivated successfully: {}", branch.getBranchId());
		return ResponseEntity.ok(response);
	}

	/**
	 * Delete a branch permanently.
	 * 
	 * @param ifscCode The IFSC code of the branch
	 * @return No content
	 */
	@DeleteMapping("/{ifscCode}")
	public ResponseEntity<Void> deleteBranch(@PathVariable String ifscCode) {
		log.warn("DELETE /api/branches/{} - Permanently deleting branch", ifscCode);

		branchService.deleteBranch(ifscCode);

		log.info("Branch deleted successfully: {}", ifscCode);
		return ResponseEntity.noContent().build();
	}
}
