package com.finsync.bankingsystem.gateway.service;

import com.finsync.bankingsystem.gateway.domain.model.Address;
import com.finsync.bankingsystem.gateway.domain.repository.AddressRepository;
import com.finsync.bankingsystem.gateway.exception.AddressException;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.validation.annotation.Validated;

import java.math.BigDecimal;
import java.util.List;
import java.util.UUID;
import java.util.stream.Collectors;

/**
 * Service layer for address management operations.
 * 
 * Provides centralized address management for all entities (customers,
 * branches, ATMs).
 * Supports GPS-based location services and address verification.
 * 
 * @author Banking System
 * @version 3.0
 */
@Slf4j
@Service
@Validated
@RequiredArgsConstructor
public class AddressService {

    private final AddressRepository addressRepository;

    /**
     * Create a new address entity.
     * 
     * @param address Address to create
     * @return Created address with generated ID
     */
    @Transactional
    public Address createAddress(Address address) {
        log.info("Creating new address in city: {}", address.getCity());

        // Generate address ID if not provided
        if (address.getAddressId() == null || address.getAddressId().isEmpty()) {
            address.setAddressId(UUID.randomUUID().toString());
        }

        // Save address
        Address savedAddress = addressRepository.save(address);

        log.info("Address created successfully: addressId={}", savedAddress.getAddressId());
        return savedAddress;
    }

    /**
     * Get address by ID.
     * 
     * @param addressId Address ID
     * @return Address entity
     * @throws BusinessException if address not found
     */
    @Transactional(readOnly = true)
    public Address getAddress(String addressId) {
        log.debug("Fetching address: addressId={}", addressId);

        return addressRepository.findById(addressId)
                .orElseThrow(
                        () -> AddressException.ADDRESS_NOT_FOUND
                                .toException("Address not found with ID: " + addressId));
    }

    /**
     * Update an existing address.
     * 
     * @param addressId      Address ID
     * @param updatedAddress Updated address details
     * @return Updated address
     * @throws BusinessException if address not found
     */
    @Transactional
    public Address updateAddress(String addressId, Address updatedAddress) {
        log.info("Updating address: addressId={}", addressId);

        // Fetch existing address
        Address address = addressRepository.findById(addressId)
                .orElseThrow(
                        () -> AddressException.ADDRESS_NOT_FOUND
                                .toException("Address not found with ID: " + addressId));

        // Mark as not new for update
        address.markAsNotNew();

        // Update fields
        if (updatedAddress.getAddressLine1() != null) {
            address.setAddressLine1(updatedAddress.getAddressLine1());
        }
        if (updatedAddress.getAddressLine2() != null) {
            address.setAddressLine2(updatedAddress.getAddressLine2());
        }
        if (updatedAddress.getCity() != null) {
            address.setCity(updatedAddress.getCity());
        }
        if (updatedAddress.getState() != null) {
            address.setState(updatedAddress.getState());
        }
        if (updatedAddress.getPostalCode() != null) {
            address.setPostalCode(updatedAddress.getPostalCode());
        }
        if (updatedAddress.getCountry() != null) {
            address.setCountry(updatedAddress.getCountry());
        }
        if (updatedAddress.getLatitude() != null) {
            address.setLatitude(updatedAddress.getLatitude());
        }
        if (updatedAddress.getLongitude() != null) {
            address.setLongitude(updatedAddress.getLongitude());
        }

        // Save updated address
        Address saved = addressRepository.save(address);

        log.info("Address updated successfully: addressId={}", addressId);
        return saved;
    }

    /**
     * Mark an address as verified.
     * 
     * @param addressId Address ID
     * @return Verified address
     * @throws BusinessException if address not found
     */
    @Transactional
    public Address verifyAddress(String addressId) {
        log.info("Verifying address: addressId={}", addressId);

        Address address = addressRepository.findById(addressId)
                .orElseThrow(() -> AddressException.ADDRESS_NOT_FOUND.toException("Address not found: " + addressId));

        address.markAsNotNew();
        address.setIsVerified(true);

        Address verified = addressRepository.save(address);

        log.info("Address verified successfully: addressId={}", addressId);
        return verified;
    }

    /**
     * Find all addresses in a city.
     * 
     * @param city City name
     * @return List of addresses in the city
     */
    @Transactional(readOnly = true)
    public List<Address> findAddressesByCity(String city) {
        log.debug("Searching addresses by city: {}", city);

        List<Address> addresses = addressRepository.findByCity(city);

        log.debug("Found {} addresses in city: {}", addresses.size(), city);
        return addresses;
    }

    /**
     * Find all addresses in a state.
     * 
     * @param state State name
     * @return List of addresses in the state
     */
    @Transactional(readOnly = true)
    public List<Address> findAddressesByState(String state) {
        log.debug("Searching addresses by state: {}", state);

        List<Address> addresses = addressRepository.findByState(state);

        log.debug("Found {} addresses in state: {}", addresses.size(), state);
        return addresses;
    }

    /**
     * Find all addresses by city and state.
     * 
     * @param city  City name
     * @param state State name
     * @return List of addresses matching city and state
     */
    @Transactional(readOnly = true)
    public List<Address> findAddressesByCityAndState(String city, String state) {
        log.debug("Searching addresses by city: {} and state: {}", city, state);

        List<Address> addresses = addressRepository.findByCityAndState(city, state);

        log.debug("Found {} addresses in city: {}, state: {}", addresses.size(), city, state);
        return addresses;
    }

    /**
     * Find all verified addresses.
     * 
     * @return List of verified addresses
     */
    @Transactional(readOnly = true)
    public List<Address> findVerifiedAddresses() {
        log.debug("Fetching all verified addresses");

        List<Address> addresses = addressRepository.findVerifiedAddresses();

        log.debug("Found {} verified addresses", addresses.size());
        return addresses;
    }

    /**
     * Find addresses with GPS coordinates.
     * 
     * @return List of addresses with latitude and longitude
     */
    @Transactional(readOnly = true)
    public List<Address> findAddressesWithGPS() {
        log.debug("Fetching addresses with GPS coordinates");

        List<Address> addresses = addressRepository.findAddressesWithGPS();

        log.debug("Found {} addresses with GPS coordinates", addresses.size());
        return addresses;
    }

    /**
     * Find nearby addresses based on GPS coordinates within a radius.
     * 
     * This is a simplified implementation using linear distance approximation.
     * For production, consider using PostGIS or similar spatial database
     * extensions.
     * 
     * @param latitude  Center point latitude
     * @param longitude Center point longitude
     * @param radiusKm  Search radius in kilometers
     * @return List of addresses within the specified radius
     */
    @Transactional(readOnly = true)
    public List<Address> findNearbyAddresses(BigDecimal latitude, BigDecimal longitude, double radiusKm) {
        log.debug("Searching addresses near lat={}, lon={} within {} km",
                latitude, longitude, radiusKm);

        // Get all addresses with GPS coordinates
        List<Address> allAddresses = addressRepository.findAddressesWithGPS();

        // Filter by distance
        List<Address> nearbyAddresses = allAddresses.stream()
                .filter(address -> {
                    double distance = calculateDistance(
                            latitude.doubleValue(), longitude.doubleValue(),
                            address.getLatitude().doubleValue(), address.getLongitude().doubleValue());
                    return distance <= radiusKm;
                })
                .collect(Collectors.toList());

        log.debug("Found {} addresses within {} km", nearbyAddresses.size(), radiusKm);
        return nearbyAddresses;
    }

    /**
     * Calculate distance between two GPS coordinates using Haversine formula.
     * 
     * @param lat1 Latitude of first point
     * @param lon1 Longitude of first point
     * @param lat2 Latitude of second point
     * @param lon2 Longitude of second point
     * @return Distance in kilometers
     */
    private double calculateDistance(double lat1, double lon1, double lat2, double lon2) {
        final int EARTH_RADIUS_KM = 6371;

        double dLat = Math.toRadians(lat2 - lat1);
        double dLon = Math.toRadians(lon2 - lon1);

        double a = Math.sin(dLat / 2) * Math.sin(dLat / 2) +
                Math.cos(Math.toRadians(lat1)) * Math.cos(Math.toRadians(lat2)) *
                        Math.sin(dLon / 2) * Math.sin(dLon / 2);

        double c = 2 * Math.atan2(Math.sqrt(a), Math.sqrt(1 - a));

        return EARTH_RADIUS_KM * c;
    }

    /**
     * Delete an address.
     * 
     * Note: This should only be used if no entities reference this address.
     * Consider soft delete or cascade delete constraints.
     * 
     * @param addressId Address ID
     * @throws BusinessException if address not found or still referenced
     */
    @Transactional
    public void deleteAddress(String addressId) {
        log.info("Deleting address: addressId={}", addressId);

        if (!addressRepository.existsById(addressId)) {
            throw AddressException.ADDRESS_NOT_FOUND.toException("Address not found with ID: " + addressId);
        }

        // TODO: Add validation to check if address is referenced by any entity
        // before deletion to prevent foreign key violations

        addressRepository.deleteById(addressId);

        log.info("Address deleted successfully: addressId={}", addressId);
    }
}
