package com.chrus.foodplanner.repository;

import com.chrus.foodplanner.model.Ingredient;
import com.chrus.foodplanner.model.User;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface IngredientRepository extends JpaRepository<Ingredient, UUID> {

    List<Ingredient> findByUserIsNullOrUser(User user);

    List<Ingredient> findByNameContainingIgnoreCase(String name);

    Optional<Ingredient> findByBarcode(String barcode);


}
