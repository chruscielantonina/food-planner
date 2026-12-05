package com.chrus.foodplanner.service;

import com.chrus.foodplanner.dto.IngredientRequest;
import com.chrus.foodplanner.dto.IngredientResponse;
import com.chrus.foodplanner.exception.ResourceNotFoundException;
import com.chrus.foodplanner.model.Ingredient;
import com.chrus.foodplanner.model.User;
import com.chrus.foodplanner.model.enums.RoleEnum;
import com.chrus.foodplanner.repository.IngredientRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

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
     * It assigns authorship to the current user and sets the verification status to false,
     * if admin true, allowing community members to contribute to the shared database.
     *
     * @param currentUser the currently authenticated user creating the ingredient
     * @param request     the data transfer object containing ingredient details
     * @return the created {@link IngredientResponse}
     * @throws IllegalStateException if an ingredient with the provided barcode already exists
     */
    @Transactional
    public IngredientResponse create(User currentUser, IngredientRequest request) {
        String normalizedBarcode = normalizeNullable(request.getBarcode());
        if (normalizedBarcode != null && ingredientRepository.existsByBarcode(normalizedBarcode)) {
            throw new IllegalStateException("Ingredient with this barcode already exists");
        }

        Ingredient ingredient = new Ingredient();
        ingredient.setUser(currentUser);

        boolean isAdmin = currentUser.getRole() == RoleEnum.ADMIN;
        ingredient.setVerified(isAdmin);
        ingredient.setHidden(false);

        applyRequestToIngredient(ingredient, request);

        Ingredient saved = ingredientRepository.save(ingredient);
        return toResponse(saved);
    }

    /**
     * Gets a list of all visible ingredients in the shared database.
     * It excludes hidden records and prioritizes verified entries.
     *
     * @return a list of {@link IngredientResponse} objects
     */
    @Transactional(readOnly = true)
    public List<IngredientResponse> getIngredients() {
        return ingredientRepository.findAllByHiddenFalseOrderByVerifiedDesc()
                .stream()
                .map(this::toResponse)
                .toList();
    }

    /**
     * Searches for visible ingredients by Polish name, English name, or brand, ignoring case differences.
     *
     * @param query the text to search for within ingredient names or brand
     * @return a list of matching {@link IngredientResponse} objects
     */
    @Transactional(readOnly = true)
    public List<IngredientResponse> searchByName(String query) {
        return ingredientRepository.searchVisible(query)
                .stream()
                .map(this::toResponse)
                .toList();
    }

    /**
     * Gets a specific ingredient by its ID.
     * If the ingredient is marked as hidden, access is restricted to its author or an administrator.
     *
     * @param currentUser the currently authenticated user requesting access
     * @param id          the unique identifier of the ingredient
     * @return the requested {@link IngredientResponse}
     * @throws ResourceNotFoundException if the ingredient is not found
     * @throws AccessDeniedException     if the ingredient is hidden and the user has no access to it
     */
    @Transactional(readOnly = true)
    public IngredientResponse getById(User currentUser, UUID id) {
        Ingredient ingredient = ingredientRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Ingredient not found"));

        if (ingredient.isHidden()) {
            boolean isOwner = ingredient.getUser() != null && ingredient.getUser().getId().equals(currentUser.getId());
            boolean isAdmin = currentUser.getRole() == RoleEnum.ADMIN;

            if (!isOwner && !isAdmin) {
                throw new AccessDeniedException("You do not have access to this hidden ingredient");
            }
        }

        return toResponse(ingredient);
    }

    /**
     * Updates an existing ingredient with new nutritional data.
     * It allows any user to correct errors in unverified ingredients, while verified
     * records are locked and can only be modified by administrators.
     *
     * @param currentUser the currently authenticated user
     * @param id          the unique identifier of the ingredient to update
     * @param request     the new ingredient data
     * @return the updated {@link IngredientResponse}
     * @throws ResourceNotFoundException if the ingredient is not found
     * @throws IllegalStateException     if the ingredient is hidden
     * @throws AccessDeniedException     if the ingredient is verified and the user is not an administrator
     */
    @Transactional
    public IngredientResponse update(User currentUser, UUID id, IngredientRequest request) {
        Ingredient ingredient = findEditable(currentUser, id);
        applyRequestToIngredient(ingredient, request);

        Ingredient saved = ingredientRepository.save(ingredient);
        return toResponse(saved);
    }

    /**
     * Performs a soft delete on a specific ingredient to protect historical meal records.
     * It ensures that only the original author or an administrator can hide the record from public view.
     *
     * @param currentUser the currently authenticated user
     * @param id          the unique identifier of the ingredient to delete
     * @throws ResourceNotFoundException if the ingredient is not found
     * @throws AccessDeniedException     if the user is not authorized to delete the ingredient
     */
    @Transactional
    public void delete(User currentUser, UUID id) {
        Ingredient ingredient = findDeletable(currentUser, id);
        ingredient.setHidden(true);
        ingredientRepository.save(ingredient);
    }

    /**
     * Verifies an ingredient to lock it from unmoderated edits.
     * This action confirms the nutritional accuracy of the community-added record.
     * Only users with administrator privileges can perform this action.
     *
     * @param currentUser the currently authenticated user
     * @param id          the unique identifier of the ingredient to verify
     * @return the updated {@link IngredientResponse}
     * @throws AccessDeniedException     if the user is not an admin
     * @throws ResourceNotFoundException if the ingredient is not found
     */
    @Transactional
    public IngredientResponse verify(User currentUser, UUID id) {
        if (currentUser.getRole() != RoleEnum.ADMIN) {
            throw new AccessDeniedException("Only administrators can verify ingredients");
        }

        Ingredient ingredient = ingredientRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Ingredient not found"));

        ingredient.setVerified(true);
        Ingredient saved = ingredientRepository.save(ingredient);

        return toResponse(saved);
    }

    private Ingredient findEditable(User currentUser, UUID id) {
        Ingredient ingredient = ingredientRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Ingredient not found"));

        if (ingredient.isHidden()) {
            throw new IllegalStateException("Cannot edit a hidden ingredient");
        }

        boolean isAdmin = currentUser.getRole() == RoleEnum.ADMIN;

        if (ingredient.isVerified() && !isAdmin) {
            throw new AccessDeniedException("This ingredient has been verified and can only be edited by an administrator");
        }

        return ingredient;
    }

    private Ingredient findDeletable(User currentUser, UUID id) {
        Ingredient ingredient = ingredientRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Ingredient not found"));

        boolean isAdmin = currentUser.getRole() == RoleEnum.ADMIN;
        boolean isOwner = ingredient.getUser() != null && ingredient.getUser().getId().equals(currentUser.getId());

        if (!isAdmin && !isOwner) {
            throw new AccessDeniedException("You can only delete your own ingredients");
        }

        if (ingredient.isVerified() && !isAdmin) {
            throw new AccessDeniedException("This ingredient has been verified and can only be deleted by an administrator");
        }

        return ingredient;
    }

    private void applyRequestToIngredient(Ingredient ingredient, IngredientRequest request) {
        ingredient.setBarcode(normalizeNullable(request.getBarcode()));
        ingredient.setName(request.getName().trim());
        ingredient.setNameEn(normalizeNullable(request.getNameEn()));
        ingredient.setBrand(normalizeNullable(request.getBrand()));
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

    private String normalizeNullable(String value) {
        return (value != null && !value.isBlank()) ? value.trim() : null;
    }

    private IngredientResponse toResponse(Ingredient ingredient) {
        return IngredientResponse.builder()
                .id(ingredient.getId())
                .barcode(ingredient.getBarcode())
                .name(ingredient.getName())
                .nameEn(ingredient.getNameEn())
                .brand(ingredient.getBrand())
                .calories100g(ingredient.getCalories100g())
                .protein100g(ingredient.getProtein100g())
                .fats100g(ingredient.getFats100g())
                .carbs100g(ingredient.getCarbs100g())
                .vitaminA100g(ingredient.getVitaminA100g())
                .vitaminC100g(ingredient.getVitaminC100g())
                .vitaminD100g(ingredient.getVitaminD100g())
                .vitaminE100g(ingredient.getVitaminE100g())
                .vitaminB12100g(ingredient.getVitaminB12100g())
                .verified(ingredient.isVerified())
                .build();
    }
}