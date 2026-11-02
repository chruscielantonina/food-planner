package com.chrus.foodplanner.repository;

import com.chrus.foodplanner.model.Ingredient;
import com.chrus.foodplanner.model.User;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

/**
 * Repository interface for managing {@link Ingredient} entities in the database.
 * Provides custom query methods to handle searches, barcode validation,
 * and data separation between global and private user ingredients.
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
     * Gets a list of ingredients whose names contain the specified text, ignoring case.
     * Useful for implementing search and autocomplete features.
     *
     * @param name the text to search for within ingredient names
     * @return a list of matching ingredients
     */
    List<Ingredient> findByNameContainingIgnoreCase(String name);

    /**
     * Gets a combined list of all global ingredients and the private ingredients
     * belonging to the specified user.
     *
     * @param user the {@link User} whose private ingredients should be included
     * @return a list of accessible ingredients for the user
     */
    List<Ingredient> findByUserIsNullOrUser(User user);

    /**
     * Gets a list of all global ingredients (ingredients not bound to any specific user).
     *
     * @return a list of global ingredients
     */
    List<Ingredient> findByUserIsNull();

    /**
     * Gets a specific ingredient only if it belongs to the specified user.
     * Used to verify ownership before performing updates or deletions.
     *
     * @param id the unique identifier of the ingredient
     * @param user the {@link User} expected to own the ingredient
     * @return an {@link Optional} containing the ingredient if it matches the ID and owner, or empty otherwise
     */
    Optional<Ingredient> findByIdAndUser(UUID id, User user);
}
