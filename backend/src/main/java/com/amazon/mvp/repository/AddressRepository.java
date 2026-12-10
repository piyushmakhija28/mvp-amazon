package com.amazon.mvp.repository;

import java.util.List;
import java.util.Optional;
import com.amazon.mvp.entity.Address;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

/**
 * Spring Data JPA repository for Address entities.
 */
public interface AddressRepository extends JpaRepository<Address, Long> {

    /**
     * Lists all addresses for a user ordered with the default address first and newest thereafter.
     *
     * @param userId user identifier
     * @return ordered list of addresses
     */
    List<Address> findByUserIdOrderByDefaultAddressDescCreatedAtDesc(Long userId);

    /**
     * Finds a single address owned by the specified user.
     *
     * @param id     address identifier
     * @param userId user identifier
     * @return optional matching address
     */
    Optional<Address> findByIdAndUserId(Long id, Long userId);

    /**
     * Counts total saved addresses for a user.
     *
     * @param userId user identifier
     * @return address count
     */
    long countByUserId(Long userId);

    /** Counts default addresses so the service can preserve one default while demoting an address. */
    long countByUserIdAndDefaultAddressTrue(Long userId);

    /**
     * Clears the default flag on all addresses belonging to a user.
     *
     * @param userId user identifier
     */
    @Modifying(clearAutomatically = true, flushAutomatically = true)
    @Query("UPDATE Address a SET a.defaultAddress = false, a.defaultUserId = null WHERE a.user.id = :userId")
    void clearDefaultForUser(@Param("userId") Long userId);
}
