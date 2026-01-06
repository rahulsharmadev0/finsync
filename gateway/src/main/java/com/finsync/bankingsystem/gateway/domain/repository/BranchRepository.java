package com.finsync.bankingsystem.gateway.domain.repository;

import com.finsync.bankingsystem.gateway.domain.entity.Branch;
import com.finsync.bankingsystem.gateway.domain.entity.Branch.BranchType;
import org.springframework.data.jdbc.repository.query.Query;
import org.springframework.data.repository.ListCrudRepository;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;

/**
 * Repository interface for Branch entity operations.
 * 
 * Provides standard CRUD operations plus custom query methods.
 */
@Repository
public interface BranchRepository extends ListCrudRepository<Branch, String> {

	/**
	 * Find branch by IFSC code.
	 * 
	 * @param ifscCode The IFSC code to search for
	 * @return Optional containing branch if found
	 */
	Optional<Branch> findByIfscCode(String ifscCode);

	/**
	 * Find all branches in a specific city.
	 * 
	 * @param city The city name
	 * @return List of branches in the city
	 */
	@Query("SELECT b.* FROM branch b JOIN address a ON b.address_id = a.address_id WHERE a.city = :city")
	List<Branch> findByCity(@Param("city") String city);

	/**
	 * Find branches by city and active status.
	 * 
	 * @param city     The city name
	 * @param isActive Whether branch is active
	 * @return List of branches matching criteria
	 */
	@Query("SELECT b.* FROM branch b JOIN address a ON b.address_id = a.address_id WHERE a.city = :city AND b.is_active = :isActive")
	List<Branch> findByCityAndIsActive(@Param("city") String city, @Param("isActive") Boolean isActive);

	/**
	 * Find all branches by type.
	 * 
	 * @param branchType The branch type (MAIN, URBAN, RURAL, EXTENSION)
	 * @return List of branches of the specified type
	 */
	List<Branch> findByBranchType(BranchType branchType);

	/**
	 * Find all active branches.
	 * 
	 * @param isActive Whether branch is active
	 * @return List of active branches
	 */
	List<Branch> findByIsActive(Boolean isActive);

	/**
	 * Find branches by state.
	 * 
	 * @param state The state name
	 * @return List of branches in the state
	 */
	@Query("SELECT b.* FROM branch b JOIN address a ON b.address_id = a.address_id WHERE a.state = :state")
	List<Branch> findByState(@Param("state") String state);

	/**
	 * Find branches by postal code.
	 * 
	 * @param postalCode The postal code
	 * @return List of branches with the postal code
	 */
	@Query("SELECT b.* FROM branch b JOIN address a ON b.address_id = a.address_id WHERE a.postal_code = :postalCode")
	List<Branch> findByPostalCode(@Param("postalCode") String postalCode);

	/**
	 * Check if a branch exists with given IFSC code.
	 * 
	 * @param ifscCode The IFSC code to check
	 * @return true if branch exists, false otherwise
	 */
	boolean existsByIfscCode(String ifscCode);
}
