package com.chrus.foodplanner.repository;

import com.chrus.foodplanner.model.ShoppingList;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

/**
 * Repository for accessing and managing {@link ShoppingList} entities.
 */
public interface ShoppingListRepository extends JpaRepository<ShoppingList, UUID> {

    List<ShoppingList> findByUserIdOrderByCreatedAtDesc(UUID userId);

    Optional<ShoppingList> findByIdAndUserId(UUID id, UUID userId);
}