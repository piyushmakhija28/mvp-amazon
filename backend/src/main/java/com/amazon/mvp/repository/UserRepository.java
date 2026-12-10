package com.amazon.mvp.repository;

import com.amazon.mvp.entity.User;
import com.amazon.mvp.enums.Role;
import java.util.Optional;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import jakarta.persistence.LockModeType;

/**
 * Spring Data JPA repository for User entities.
 */
public interface UserRepository extends JpaRepository<User, Long> {

    /** Serializes per-user mutations that must preserve account-scoped invariants. */
    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("SELECT u FROM User u WHERE u.id = :userId")
    Optional<User> findByIdForUpdate(@Param("userId") Long userId);

    /** Locks the administrator set in stable ID order before any role/enabled mutation. */
    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("SELECT u FROM User u WHERE u.role = :role ORDER BY u.id")
    java.util.List<User> findByRoleForUpdate(@Param("role") Role role);

    /**
     * Finds a user by case-insensitive email address.
     *
     * @param email user email
     * @return matching user if present
     */
    Optional<User> findByEmailIgnoreCase(String email);

    /**
     * Checks whether a user with the given email already exists.
     *
     * @param email email address to check
     * @return true if email is already registered
     */
    boolean existsByEmailIgnoreCase(String email);

    /** Counts registered users in the requested role for dashboard summaries. */
    long countByRole(Role role);

    /** Counts enabled accounts with the requested role for production bootstrap checks. */
    long countByRoleAndEnabled(Role role, boolean enabled);

    /**
     * Lists users ordered by creation timestamp descending for administrative review.
     *
     * @param pageable pagination descriptor
     * @return page of users
     */
    Page<User> findAllByOrderByCreatedAtDescIdDesc(Pageable pageable);
}
