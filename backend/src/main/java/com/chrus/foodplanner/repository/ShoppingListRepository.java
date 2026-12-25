package com.chrus.foodplanner.repository;

import com.chrus.foodplanner.model.ShoppingList;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

/**
 * Repository interface for managing {@link ShoppingList} entities in the database.
 * It provides methods to retrieve the lists of a specific user.
 * The products on the lists are handled by {@link ShoppingListItemRepository}.
 */
public interface ShoppingListRepository extends JpaRepository<ShoppingList, UUID> {

    /**
     * Retrieves all shopping lists of a user, with the newest ones first.
     *
     * @param userId the unique identifier of the user
     * @return a list of the user's shopping lists
     */
    List<ShoppingList> findByUserIdOrderByCreatedAtDesc(UUID userId);

    /**
     * Finds a shopping list only if it belongs to the given user.
     *
     * @param id     the unique identifier of the shopping list
     * @param userId the unique identifier of the user
     * @return an {@link Optional} containing the list, or empty if it does not exist or belongs to another user
     */
    Optional<ShoppingList> findByIdAndUserId(UUID id, UUID userId);
}