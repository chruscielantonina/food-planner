package com.chrus.foodplanner.repository;

import com.chrus.foodplanner.model.ShoppingListItem;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

/**
 * Repository for accessing and managing individual {@link ShoppingListItem} records.
 */
public interface ShoppingListItemRepository extends JpaRepository<ShoppingListItem, UUID> {

    List<ShoppingListItem> findByShoppingListIdOrderByIsBoughtAscIdAsc(UUID shoppingListId);

    Optional<ShoppingListItem> findByIdAndShoppingListIdAndShoppingListUserId(
            UUID id,
            UUID shoppingListId,
            UUID userId
    );

    List<ShoppingListItem> findByShoppingListIdAndIsBoughtTrue(UUID shoppingListId);
}