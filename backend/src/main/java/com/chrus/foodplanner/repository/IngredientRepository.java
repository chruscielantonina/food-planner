package com.chrus.foodplanner.repository;

import com.chrus.foodplanner.model.Ingredient;
import com.chrus.foodplanner.model.User;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface IngredientRepository extends JpaRepository<Ingredient, UUID> {

    Optional<Ingredient> findByBarcode(String barcode);

    boolean existsByBarcode(String barcode);

    List<Ingredient> findByNameContainingIgnoreCase(String name);

    List<Ingredient> findByUserIsNullOrUser(User user);

    List<Ingredient> findByUserIsNull();

    Optional<Ingredient> findByIdAndUser(UUID id, User user);
}
