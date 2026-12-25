package com.chrus.foodplanner.repository;

import com.chrus.foodplanner.model.PantryItem;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.time.LocalDate;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

/**
 * Repository interface for managing {@link PantryItem} entities, which are the products stored in pantries.
 * It provides methods to retrieve products by expiration date and to delete those that have already expired.
 * Basic CRUD operations are provided by {@link JpaRepository}.
 */
public interface PantryItemRepository extends JpaRepository<PantryItem, UUID> {

    /**
     * Retrieves all products of a pantry, sorted by expiration date.
     * Products without an expiration date are listed last.
     *
     * @param pantryId the unique identifier of the pantry
     * @return a sorted list of products
     */
    @Query("SELECT pi FROM PantryItem pi WHERE pi.pantry.id = :pantryId ORDER BY pi.expirationDate ASC NULLS LAST, pi.id ASC")
    List<PantryItem> findAllByPantryIdOrderByExpirationDate(@Param("pantryId") UUID pantryId);

    /**
     * Finds a product only if it is stored in the pantry of the given user.
     *
     * @param id     the unique identifier of the pantry item
     * @param userId the unique identifier of the user
     * @return an {@link Optional} containing the item, or empty if it does not exist or belongs to another user
     */
    Optional<PantryItem> findByIdAndPantryUserId(UUID id, UUID userId);

    /**
     * Retrieves the user's products that expire on or before the given date, including those already expired.
     * Products without an expiration date are left out.
     *
     * @param userId        the unique identifier of the user
     * @param thresholdDate the latest expiration date to include
     * @return a list of products sorted by expiration date
     */
    @Query("SELECT pi FROM PantryItem pi WHERE pi.pantry.user.id = :userId AND pi.expirationDate IS NOT NULL AND pi.expirationDate <= :thresholdDate ORDER BY pi.expirationDate ASC")
    List<PantryItem> findExpiringItems(@Param("userId") UUID userId, @Param("thresholdDate") LocalDate thresholdDate);

    /**
     * Deletes all products of a pantry whose expiration date has passed.
     *
     * @param pantryId the unique identifier of the pantry
     * @param today    the current date; products with an earlier expiration date are deleted
     * @return the number of deleted products
     */
    @Modifying
    @Query("DELETE FROM PantryItem pi WHERE pi.pantry.id = :pantryId AND pi.expirationDate IS NOT NULL AND pi.expirationDate < :today")
    int deleteExpiredByPantryId(@Param("pantryId") UUID pantryId, @Param("today") LocalDate today);

}
