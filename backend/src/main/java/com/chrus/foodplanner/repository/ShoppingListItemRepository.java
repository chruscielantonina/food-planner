package com.chrus.foodplanner.repository;

import com.chrus.foodplanner.model.ShoppingListItem;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

/**
 * Repository interface for managing individual {@link ShoppingListItem} records.
 * It provides methods to retrieve the products of a shopping list, including only those already bought.
 * Basic CRUD operations are provided by {@link JpaRepository}.
 */
public interface ShoppingListItemRepository extends JpaRepository<ShoppingListItem, UUID> {

    /**
     * Retrieves all products of a shopping list, with those not bought yet listed first.
     *
     * @param shoppingListId the unique identifier of the shopping list
     * @return a list of products on the list
     */
    List<ShoppingListItem> findByShoppingListIdOrderByIsBoughtAscIdAsc(UUID shoppingListId);

    /**
     * Finds a product only if it is on the given shopping list and the list belongs to the given user.
     *
     * @param id             the unique identifier of the list item
     * @param shoppingListId the unique identifier of the shopping list
     * @param userId         the unique identifier of the user
     * @return an {@link Optional} containing the item, or empty if any of the conditions is not met
     */
    Optional<ShoppingListItem> findByIdAndShoppingListIdAndShoppingListUserId(
            UUID id,
            UUID shoppingListId,
            UUID userId
    );

    /**
     * Retrieves the products marked as bought, which can be moved to the pantry.
     *
     * @param shoppingListId the unique identifier of the shopping list
     * @return a list of bought products
     */
    List<ShoppingListItem> findByShoppingListIdAndIsBoughtTrue(UUID shoppingListId);
}