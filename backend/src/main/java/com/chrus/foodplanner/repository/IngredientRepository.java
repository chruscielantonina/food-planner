package com.chrus.foodplanner.repository;

import com.chrus.foodplanner.model.Ingredient;
import com.chrus.foodplanner.model.User;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

/**
 * Repository interface for managing {@link Ingredient} entities in the shared database.
 * Provides custom query methods for browsing, searching and barcode validation.
 * Most of them distinguish between visible ingredients and those hidden after being deleted.
 */
public interface IngredientRepository extends JpaRepository<Ingredient, UUID> {

    /**
     * Gets an ingredient by its unique barcode.
     *
     * @param barcode the barcode to search for
     * @return an {@link Optional} containing the ingredient if found, or empty otherwise
     */
    Optional<Ingredient> findByBarcode(String barcode);

    /**
     * Checks if an ingredient with the specified barcode already exists in the database.
     *
     * @param barcode the barcode to check
     * @return true if the barcode exists, false otherwise
     */
    boolean existsByBarcode(String barcode);

    /**
     * Gets a list of visible ingredients whose names contain the specified text, ignoring case.
     * It automatically excludes hidden items and sorts the results to show verified ingredients first.
     *
     * @param name the text to search for within ingredient names
     * @return a list of matching, visible ingredients
     */
    List<Ingredient> findByNameContainingIgnoreCaseAndHiddenFalseOrderByVerifiedDesc(String name);

    /**
     * Gets a list of all visible ingredients available in the shared database.
     * It automatically excludes hidden items and sorts the results to show verified ingredients first.
     *
     * @return a list of all visible ingredients
     */
    List<Ingredient> findAllByHiddenFalseOrderByVerifiedDesc();

    /**
     * Gets all hidden (soft-deleted) ingredients, sorted by name.
     * Used by administrators to review and restore hidden records.
     *
     * @return a list of hidden ingredients
     */
    List<Ingredient> findAllByHiddenTrueOrderByNameAsc();

    /**
     * Gets a specific ingredient only if it belongs to the specified user.
     * Used to verify ownership before performing updates or deletions.
     *
     * @param id the unique identifier of the ingredient
     * @param user the {@link User} expected to own the ingredient
     * @return an {@link Optional} containing the ingredient if it matches the ID and owner, or empty otherwise
     */
    Optional<Ingredient> findByIdAndUser(UUID id, User user);

    /**
     * Gets visible ingredients whose Polish name, English name, brand or barcode contains the query
     * (names and brand ignore case). Verified ingredients come first.
     *
     * @param query the text or barcode fragment to search for
     * @return a list of matching, visible ingredients
     */
    @Query("""
        SELECT i FROM Ingredient i
        WHERE i.hidden = false
          AND (
              LOWER(i.name) LIKE LOWER(CONCAT('%', :query, '%'))
              OR (i.nameEn IS NOT NULL AND LOWER(i.nameEn) LIKE LOWER(CONCAT('%', :query, '%')))
              OR (i.brand IS NOT NULL AND LOWER(i.brand) LIKE LOWER(CONCAT('%', :query, '%')))
              OR (i.barcode IS NOT NULL AND i.barcode LIKE CONCAT('%', :query, '%'))
          )
        ORDER BY i.verified DESC
        """)
    List<Ingredient> searchVisible(@Param("query") String query);
}
