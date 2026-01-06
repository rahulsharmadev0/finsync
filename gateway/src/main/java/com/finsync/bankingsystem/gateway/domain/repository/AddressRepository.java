package com.finsync.bankingsystem.gateway.domain.repository;

import com.finsync.bankingsystem.gateway.domain.entity.Address;

import java.util.List;

import org.springframework.data.jdbc.repository.query.Query;
import org.springframework.data.repository.ListCrudRepository;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

/**
 * Repository interface for Address entity operations.
 * 
 * Provides CRUD operations and custom queries for address management.
 * Addresses are reusable across all entities (customers, branches, ATMs, etc.).
 */
@Repository
public interface AddressRepository extends ListCrudRepository<Address, String> {
	
	/**
	 * Find addresses by city.
	 * 
	 * @param city City name
	 * @return List of addresses in the specified city
	 */
	@Query("SELECT * FROM address WHERE city = :city")
	List<Address> findByCity(@Param("city") String city);
	
	/**
	 * Find addresses by state.
	 * 
	 * @param state State name
	 * @return List of addresses in the specified state
	 */
	@Query("SELECT * FROM address WHERE state = :state")
	List<Address> findByState(@Param("state") String state);
	
	/**
	 * Find addresses by postal code.
	 * 
	 * @param postalCode Postal/PIN code
	 * @return List of addresses with the specified postal code
	 */
	@Query("SELECT * FROM address WHERE postal_code = :postalCode")
	List<Address> findByPostalCode(@Param("postalCode") String postalCode);
	
	/**
	 * Find addresses by city and state.
	 * 
	 * @param city City name
	 * @param state State name
	 * @return List of addresses matching both city and state
	 */
	@Query("SELECT * FROM address WHERE city = :city AND state = :state")
	List<Address> findByCityAndState(@Param("city") String city, @Param("state") String state);
	
	/**
	 * Find verified addresses only.
	 * 
	 * @return List of verified addresses
	 */
	@Query("SELECT * FROM address WHERE is_verified = TRUE")
	List<Address> findVerifiedAddresses();
	
	/**
	 * Find addresses with GPS coordinates.
	 * 
	 * @return List of addresses that have latitude and longitude set
	 */
	@Query("SELECT * FROM address WHERE latitude IS NOT NULL AND longitude IS NOT NULL")
	List<Address> findAddressesWithGPS();
	
	/**
	 * Find addresses within a city that are verified.
	 * 
	 * @param city City name
	 * @return List of verified addresses in the specified city
	 */
	@Query("SELECT * FROM address WHERE city = :city AND is_verified = TRUE")
	List<Address> findVerifiedAddressesByCity(@Param("city") String city);
}
