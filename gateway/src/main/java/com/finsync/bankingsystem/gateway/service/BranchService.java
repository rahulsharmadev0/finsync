package com.finsync.bankingsystem.gateway.service;

import com.finsync.bankingsystem.gateway.domain.model.Address;
import com.finsync.bankingsystem.gateway.domain.model.Branch;
import com.finsync.bankingsystem.gateway.domain.model.Branch.BranchType;
import com.finsync.bankingsystem.gateway.domain.repository.AddressRepository;
import com.finsync.bankingsystem.gateway.domain.repository.BranchRepository;
import com.finsync.bankingsystem.gateway.exception.AddressException;
import com.finsync.bankingsystem.gateway.exception.BranchException;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.List;
import java.util.UUID;

/**
 * Service layer for branch management operations.
 * 
 * Handles CRUD operations for branches including search and filtering.
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class BranchService {

	private final BranchRepository branchRepository;
	private final AddressRepository addressRepository;
	private final AddressService addressService;

	/**
	 * Get all branches.
	 * 
	 * @return List of all branches
	 */
	@Transactional(readOnly = true)
	public List<Branch> getAllBranches() {
		log.debug("Fetching all branches");
		return branchRepository.findAll();
	}

	/**
	 * Get all active branches.
	 * 
	 * @return List of active branches
	 */
	@Transactional(readOnly = true)
	public List<Branch> getActiveBranches() {
		log.debug("Fetching all active branches");
		return branchRepository.findByIsActive(true);
	}

	/**
	 * Get branch by IFSC code.
	 * 
	 * @param ifscCode The IFSC code
	 * @return Branch entity
	 * @throws BusinessException if branch not found
	 */
	@Transactional(readOnly = true)
	public Branch getBranchByIfscCode(String ifscCode) {
		log.debug("Fetching branch with IFSC: {}", ifscCode);
		return branchRepository.findByIfscCode(ifscCode)
				.orElseThrow(
						() -> BranchException.BRANCH_NOT_FOUND.toException("Branch not found with IFSC: " + ifscCode));
	}

	/**
	 * Get branch by ID.
	 * 
	 * @param branchId The branch ID
	 * @return Branch entity
	 * @throws BusinessException if branch not found
	 */
	@Transactional(readOnly = true)
	public Branch getBranchById(String branchId) {
		log.debug("Fetching branch with ID: {}", branchId);
		return branchRepository.findById(branchId)
				.orElseThrow(
						() -> BranchException.BRANCH_NOT_FOUND.toException("Branch not found with ID: " + branchId));
	}

	/**
	 * Search branches by city.
	 * 
	 * @param city The city name
	 * @return List of branches in the city
	 */
	@Transactional(readOnly = true)
	public List<Branch> searchBranchesByCity(String city) {
		log.debug("Searching branches in city: {}", city);
		return branchRepository.findByCity(city);
	}

	/**
	 * Search active branches by city.
	 * 
	 * @param city The city name
	 * @return List of active branches in the city
	 */
	@Transactional(readOnly = true)
	public List<Branch> searchActiveBranchesByCity(String city) {
		log.debug("Searching active branches in city: {}", city);
		return branchRepository.findByCityAndIsActive(city, true);
	}

	/**
	 * Search branches by state.
	 * 
	 * @param state The state name
	 * @return List of branches in the state
	 */
	@Transactional(readOnly = true)
	public List<Branch> searchBranchesByState(String state) {
		log.debug("Searching branches in state: {}", state);
		return branchRepository.findByState(state);
	}

	/**
	 * Get branches by type.
	 * 
	 * @param branchType The branch type
	 * @return List of branches of the specified type
	 */
	@Transactional(readOnly = true)
	public List<Branch> getBranchesByType(BranchType branchType) {
		log.debug("Fetching branches of type: {}", branchType);
		return branchRepository.findByBranchType(branchType);
	}

	/**
	 * Create a new branch.
	 * 
	 * NOTE: This method expects branch.getAddressId() to be null.
	 * Address details should be provided via a separate Address object parameter.
	 * 
	 * @param branch  The branch to create (addressId should be null)
	 * @param address The address entity for the branch
	 * @return Created branch
	 * @throws BusinessException if IFSC code already exists
	 */
	@Transactional
	public Branch createBranch(Branch branch, Address address) {
		log.info("Creating new branch with IFSC: {}", branch.getIfscCode());

		// Validate IFSC code uniqueness
		if (branchRepository.existsByIfscCode(branch.getIfscCode())) {
			throw BranchException.BRANCH_ALREADY_EXISTS
					.toException("Branch with IFSC " + branch.getIfscCode() + " already exists");
		}

		// 1. Create Address entity first
		if (address == null) {
			throw BranchException.INVALID_BRANCH_DATA.toException("Address is required for branch creation");
		}

		Address savedAddress = addressService.createAddress(address);
		log.debug("Created address for branch: {}", savedAddress.getAddressId());

		// 2. Generate branch ID if not provided
		if (branch.getBranchId() == null || branch.getBranchId().isEmpty()) {
			branch.setBranchId(generateBranchId());
		}

		// 3. Set address FK on branch
		branch.setAddressId(savedAddress.getAddressId());

		// 4. Set timestamps
		branch.setCreatedAt(LocalDateTime.now());
		branch.setUpdatedAt(LocalDateTime.now());

		// Mark as new for Spring Data JDBC
		branch.markAsNotNew();

		// 5. Save branch
		Branch savedBranch = branchRepository.save(branch);
		log.info("Successfully created branch: {} with address: {}",
				savedBranch.getBranchId(), savedAddress.getAddressId());

		return savedBranch;
	}

	/**
	 * Create a new branch (backwards compatibility).
	 * 
	 * WARNING: This method is deprecated. Branch should have addressId already set.
	 * Use createBranch(Branch, Address) instead.
	 * 
	 * @param branch The branch to create with addressId already set
	 * @return Created branch
	 * @throws BusinessException if IFSC code already exists or address not found
	 * @deprecated Use createBranch(Branch, Address) instead
	 */
	@Deprecated
	@Transactional
	public Branch createBranch(Branch branch) {
		log.info("Creating new branch with IFSC: {} (deprecated method)", branch.getIfscCode());

		// Validate IFSC code uniqueness
		if (branchRepository.existsByIfscCode(branch.getIfscCode())) {
			throw BranchException.BRANCH_ALREADY_EXISTS
					.toException("Branch with IFSC " + branch.getIfscCode() + " already exists");
		}

		// Validate addressId exists
		if (branch.getAddressId() == null) {
			throw BranchException.INVALID_BRANCH_DATA.toException("Address ID is required for branch creation");
		}

		// Validate address exists
		addressRepository.findById(branch.getAddressId())
				.orElseThrow(() -> AddressException.ADDRESS_NOT_FOUND.toException(
						"Address not found: " + branch.getAddressId()));

		// Generate branch ID if not provided
		if (branch.getBranchId() == null || branch.getBranchId().isEmpty()) {
			branch.setBranchId(generateBranchId());
		}

		// Set timestamps
		branch.setCreatedAt(LocalDateTime.now());
		branch.setUpdatedAt(LocalDateTime.now());

		// Mark as new for Spring Data JDBC
		branch.markAsNotNew();

		Branch savedBranch = branchRepository.save(branch);
		log.info("Successfully created branch: {}", savedBranch.getBranchId());

		return savedBranch;
	}

	/**
	 * Update an existing branch.
	 * 
	 * @param ifscCode      The IFSC code of the branch to update
	 * @param updatedBranch The updated branch details
	 * @return Updated branch
	 * @throws BusinessException if branch not found
	 */
	@Transactional
	public Branch updateBranch(String ifscCode, Branch updatedBranch) {
		log.info("Updating branch with IFSC: {}", ifscCode);

		Branch existingBranch = getBranchByIfscCode(ifscCode);

		// Update non-address fields (IFSC code cannot be changed)
		existingBranch.setBranchName(updatedBranch.getBranchName());
		existingBranch.setBranchType(updatedBranch.getBranchType());
		existingBranch.setManagerName(updatedBranch.getManagerName());
		existingBranch.setContactPhone(updatedBranch.getContactPhone());
		existingBranch.setContactEmail(updatedBranch.getContactEmail());
		existingBranch.setServicesOffered(updatedBranch.getServicesOffered());
		existingBranch.setWorkingHours(updatedBranch.getWorkingHours());
		existingBranch.setEstablishedDate(updatedBranch.getEstablishedDate());

		// Update address separately if addressId changed
		if (updatedBranch.getAddressId() != null
				&& !updatedBranch.getAddressId().equals(existingBranch.getAddressId())) {
			// Validate new address exists
			addressRepository.findById(updatedBranch.getAddressId())
					.orElseThrow(() -> BranchException.BRANCH_NOT_FOUND.toException(
							"Address not found for branch update: " + updatedBranch.getAddressId()));

			existingBranch.setAddressId(updatedBranch.getAddressId());
			log.debug("Updated branch address to: {}", updatedBranch.getAddressId());
		}

		existingBranch.setUpdatedAt(LocalDateTime.now());

		// Mark as not new for Spring Data JDBC update
		existingBranch.markAsNotNew();

		Branch savedBranch = branchRepository.save(existingBranch);
		log.info("Successfully updated branch: {}", savedBranch.getBranchId());

		return savedBranch;
	}

	/**
	 * Activate a branch.
	 * 
	 * @param ifscCode The IFSC code of the branch
	 * @return Activated branch
	 * @throws BusinessException if branch not found
	 */
	@Transactional
	public Branch activateBranch(String ifscCode) {
		log.info("Activating branch with IFSC: {}", ifscCode);

		Branch branch = getBranchByIfscCode(ifscCode);
		branch.setIsActive(true);
		branch.setUpdatedAt(LocalDateTime.now());
		branch.markAsNotNew();

		return branchRepository.save(branch);
	}

	/**
	 * Deactivate a branch (soft delete).
	 * 
	 * @param ifscCode The IFSC code of the branch
	 * @return Deactivated branch
	 * @throws BusinessException if branch not found
	 */
	@Transactional
	public Branch deactivateBranch(String ifscCode) {
		log.info("Deactivating branch with IFSC: {}", ifscCode);

		Branch branch = getBranchByIfscCode(ifscCode);
		branch.setIsActive(false);
		branch.setUpdatedAt(LocalDateTime.now());
		branch.markAsNotNew();

		return branchRepository.save(branch);
	}

	/**
	 * Delete a branch permanently.
	 * 
	 * @param ifscCode The IFSC code of the branch
	 * @throws BusinessException if branch not found
	 */
	@Transactional
	public void deleteBranch(String ifscCode) {
		log.warn("Permanently deleting branch with IFSC: {}", ifscCode);

		Branch branch = getBranchByIfscCode(ifscCode);
		branchRepository.delete(branch);

		log.info("Successfully deleted branch: {}", branch.getBranchId());
	}

	/**
	 * Generate a unique branch ID.
	 * 
	 * @return Generated branch ID
	 */
	private String generateBranchId() {
		return "BRANCH-" + UUID.randomUUID().toString().substring(0, 8).toUpperCase();
	}
}
