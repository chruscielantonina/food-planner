package com.chrus.foodplanner.service;

import com.chrus.foodplanner.dto.IngredientRequest;
import com.chrus.foodplanner.dto.IngredientResponse;
import com.chrus.foodplanner.model.Ingredient;
import com.chrus.foodplanner.model.User;
import com.chrus.foodplanner.model.enums.RoleEnum;
import com.chrus.foodplanner.repository.IngredientRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;

import java.util.List;
import java.util.UUID;

@Service
@RequiredArgsConstructor
public class IngredientService {

    private final IngredientRepository ingredientRepository;

    public IngredientResponse create(User currentUser, IngredientRequest request) {
        if (request.getBarcode() != null && ingredientRepository.existsByBarcode(request.getBarcode())) {
            throw new IllegalStateException("Ingredient with this barcode already exists");
        }

        Ingredient ingredient = new Ingredient();

        boolean isAdmin = currentUser.getRole() == RoleEnum.ADMIN;
        ingredient.setUser(isAdmin ? null : currentUser);

        applyRequestToIngredient(ingredient, request);

        Ingredient saved = ingredientRepository.save(ingredient);
        return toResponse(saved);
    }

    public List<IngredientResponse> getVisibleIngredients(User currentUser) {
        return ingredientRepository.findByUserIsNullOrUser(currentUser)
                .stream()
                .map(this::toResponse)
                .toList();
    }

    public List<IngredientResponse> searchByName(String name) {
        return ingredientRepository.findByNameContainingIgnoreCase(name)
                .stream()
                .map(this::toResponse)
                .toList();
    }

    public IngredientResponse getById(User currentUser, UUID id) {
        Ingredient ingredient = ingredientRepository.findById(id)
                .orElseThrow(() -> new IllegalStateException("Ingredient not found"));

        if (!ingredient.isGlobal() && !ingredient.getUser().equals(currentUser)) {
            throw new IllegalStateException("You do not have access to this ingredient");
        }

        return toResponse(ingredient);
    }

    public IngredientResponse update(User currentUser, UUID id, IngredientRequest request) {
        Ingredient ingredient = findEditable(currentUser, id);
        applyRequestToIngredient(ingredient, request);

        Ingredient saved = ingredientRepository.save(ingredient);
        return toResponse(saved);
    }

    public void delete(User currentUser, UUID id) {
        Ingredient ingredient = findEditable(currentUser, id);
        ingredientRepository.delete(ingredient);
    }

    private Ingredient findEditable(User currentUser, UUID id) {
        boolean isAdmin = currentUser.getRole() == RoleEnum.ADMIN;

        if (isAdmin) {
            Ingredient ingredient = ingredientRepository.findById(id)
                    .orElseThrow(() -> new IllegalStateException("Ingredient not found"));

            if (!ingredient.isGlobal()) {
                throw new IllegalStateException("Admin can only manage global ingredients");
            }
            return ingredient;
        }

        return ingredientRepository.findByIdAndUser(id, currentUser)
                .orElseThrow(() -> new IllegalStateException("Ingredient not found or not owned by you"));
    }

    private void applyRequestToIngredient(Ingredient ingredient, IngredientRequest request) {
        ingredient.setBarcode(request.getBarcode());
        ingredient.setName(request.getName());
        ingredient.setCalories100g(request.getCalories100g());
        ingredient.setProtein100g(request.getProtein100g());
        ingredient.setFats100g(request.getFats100g());
        ingredient.setCarbs100g(request.getCarbs100g());
        ingredient.setVitaminA100g(request.getVitaminA100g());
        ingredient.setVitaminC100g(request.getVitaminC100g());
        ingredient.setVitaminD100g(request.getVitaminD100g());
        ingredient.setVitaminE100g(request.getVitaminE100g());
        ingredient.setVitaminB12100g(request.getVitaminB12100g());
    }

    private IngredientResponse toResponse(Ingredient ingredient) {
        return new IngredientResponse(
                ingredient.getId(),
                ingredient.getBarcode(),
                ingredient.getName(),
                ingredient.getCalories100g(),
                ingredient.getProtein100g(),
                ingredient.getFats100g(),
                ingredient.getCarbs100g(),
                ingredient.getVitaminA100g(),
                ingredient.getVitaminC100g(),
                ingredient.getVitaminD100g(),
                ingredient.getVitaminE100g(),
                ingredient.getVitaminB12100g(),
                ingredient.isGlobal()
        );
    }
}
