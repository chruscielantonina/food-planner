package com.chrus.foodplanner.repository;

import com.chrus.foodplanner.model.User;
import com.chrus.foodplanner.model.enums.RoleEnum;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.Optional;
import java.util.UUID;

/**
 * Repository interface for managing {@link User} entities in the database.
 * Provides methods to find users by email address or role and to check whether an email is already taken.
 * Basic CRUD operations are provided by {@link JpaRepository}.
 */
public interface UserRepository extends JpaRepository<User, UUID> {

    /**
     * Finds a user by their email address.
     *
     * @param email the email to search for
     * @return an {@link Optional} containing the found user, or empty if not found
     */
    Optional<User> findByEmail(String email);

    /**
     * Checks if a user with the given email already exists in the database.
     *
     * @param email the email to check
     * @return true if the email exists, false otherwise
     */
    boolean existsByEmail(String email);

    /**
     * Finds the oldest account with the given role.
     *
     * @param role the role to search for
     * @return an {@link Optional} containing the found user, or empty if no account has this role
     */
    Optional<User> findFirstByRoleOrderByCreatedAtAsc(RoleEnum role);
}