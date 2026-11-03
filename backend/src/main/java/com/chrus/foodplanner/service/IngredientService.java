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

/**
 * Service responsible for managing food ingredients.
 * It handles the business logic and access control for both global (admin-created)
 * and private (user-created) ingredients.
 */
@Service
@RequiredArgsConstructor
public class IngredientService {

    private final IngredientRepository ingredientRepository;

    /**
     * Creates a new ingredient based on the provided request.
     * If the current user is an admin, the ingredient becomes global.
     * Otherwise, it is saved as a private ingredient belonging to the user.
     *
     * @param currentUser the currently authenticated user
     * @param request the data transfer object containing ingredient details
     * @return the created {@link IngredientResponse}
     * @throws IllegalStateException if an ingredient with the provided barcode already exists
     */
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

    /**
     * Gets a list of all ingredients visible to the current user.
     * This includes both global ingredients and the user's private ingredients.
     *
     * @param currentUser the currently authenticated user
     * @return a list of {@link IngredientResponse} objects
     */
    public List<IngredientResponse> getVisibleIngredients(User currentUser) {
        return ingredientRepository.findByUserIsNullOrUser(currentUser)
                .stream()
                .map(this::toResponse)
                .toList();
    }

    /**
     * Searches for ingredients by their name, ignoring case differences.
     *
     * @param name the text to search for within ingredient names
     * @return a list of matching {@link IngredientResponse} objects
     */
    public List<IngredientResponse> searchByName(String name) {
        return ingredientRepository.findByNameContainingIgnoreCase(name)
                .stream()
                .map(this::toResponse)
                .toList();
    }

    /**
     * Gets a specific ingredient by its ID, ensuring the user has access to it.
     *
     * @param currentUser the currently authenticated user requesting access
     * @param id the unique identifier of the ingredient
     * @return the requested {@link IngredientResponse}
     * @throws IllegalStateException if the ingredient is not found or the user lacks access
     */
    public IngredientResponse getById(User currentUser, UUID id) {
        Ingredient ingredient = ingredientRepository.findById(id)
                .orElseThrow(() -> new IllegalStateException("Ingredient not found"));

        if (!ingredient.isGlobal() && !ingredient.getUser().getId().equals(currentUser.getId())) {
            throw new IllegalStateException("You do not have access to this ingredient");
        }

        return toResponse(ingredient);
    }

    /**
     * Updates an existing ingredient with new data.
     * Verifies that the user has the appropriate permissions to edit the item.
     *
     * @param currentUser the currently authenticated user
     * @param id the unique identifier of the ingredient to update
     * @param request the new ingredient data
     * @return the updated {@link IngredientResponse}
     * @throws IllegalStateException if the ingredient is not found or cannot be edited by the user
     */
    public IngredientResponse update(User currentUser, UUID id, IngredientRequest request) {
        Ingredient ingredient = findEditable(currentUser, id);
        applyRequestToIngredient(ingredient, request);

        Ingredient saved = ingredientRepository.save(ingredient);
        return toResponse(saved);
    }

    /**
     * Deletes a specific ingredient from the database.
     * Verifies that the user has the appropriate permissions to delete the item.
     *
     * @param currentUser the currently authenticated user
     * @param id the unique identifier of the ingredient to delete
     * @throws IllegalStateException if the ingredient is not found or cannot be deleted by the user
     */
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
