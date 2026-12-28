package com.chrus.foodplanner.service;

import com.chrus.foodplanner.dto.IngredientRequest;
import com.chrus.foodplanner.dto.IngredientResponse;
import com.chrus.foodplanner.exception.DuplicateResourceException;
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
 * Service responsible for managing food ingredients in the database shared by all users.
 * Any user can add an ingredient and correct one that has not been verified yet, while verified
 * ingredients can be changed only by administrators. Deleted ingredients are hidden instead of being removed,
 * so the meals that use them stay complete.
 */
@Service
@RequiredArgsConstructor
public class IngredientService {

    /** Provides access to the ingredients stored in the database. */
    private final IngredientRepository ingredientRepository;

    /**
     * Adds a new ingredient to the shared database.
     * Ingredients added by an administrator are verified right away.
     *
     * @param currentUser the currently authenticated user
     * @param request     the names, nutritional values and weights of the ingredient
     * @return the created ingredient
     * @throws DuplicateResourceException if an ingredient with the same barcode already exists
     */
    @Transactional
    public IngredientResponse create(User currentUser, IngredientRequest request) {
        String normalizedBarcode = normalizeNullable(request.getBarcode());
        if (normalizedBarcode != null && ingredientRepository.existsByBarcode(normalizedBarcode)) {
            throw new DuplicateResourceException("Ingredient with this barcode already exists");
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
     * Retrieves all visible ingredients, with the verified ones first.
     *
     * @return a list of visible ingredients
     */
    @Transactional(readOnly = true)
    public List<IngredientResponse> getIngredients() {
        return ingredientRepository.findAllByHiddenFalseOrderByVerifiedDesc()
                .stream()
                .map(this::toResponse)
                .toList();
    }

    /**
     * Retrieves all hidden (deleted) ingredients sorted by name. Only administrators can perform this action.
     *
     * @param currentUser the currently authenticated user
     * @return a list of hidden ingredients
     * @throws AccessDeniedException if the user is not an administrator
     */
    @Transactional(readOnly = true)
    public List<IngredientResponse> getHiddenIngredients(User currentUser) {
        requireAdmin(currentUser, "Only administrators can browse hidden ingredients");

        return ingredientRepository.findAllByHiddenTrueOrderByNameAsc()
                .stream()
                .map(this::toResponse)
                .toList();
    }

    /**
     * Searches visible ingredients by name, brand or barcode.
     *
     * @param query the text to search for
     * @return a list of matching ingredients
     */
    @Transactional(readOnly = true)
    public List<IngredientResponse> searchByName(String query) {
        return ingredientRepository.searchVisible(query)
                .stream()
                .map(this::toResponse)
                .toList();
    }

    /**
     * Retrieves a single ingredient. A hidden one is available only to its author and administrators.
     *
     * @param currentUser the currently authenticated user
     * @param id          the unique identifier of the ingredient
     * @return the requested ingredient
     * @throws ResourceNotFoundException if the ingredient does not exist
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
     * Updates an existing ingredient. Unverified ingredients can be corrected by any user,
     * verified ones only by administrators.
     *
     * @param currentUser the currently authenticated user
     * @param id          the unique identifier of the ingredient to update
     * @param request     the new data of the ingredient
     * @return the updated ingredient
     * @throws ResourceNotFoundException if the ingredient does not exist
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
     * Hides an ingredient (soft delete). Users can delete only their own unverified ingredients,
     * administrators can delete any of them.
     *
     * @param currentUser the currently authenticated user
     * @param id          the unique identifier of the ingredient to delete
     * @throws ResourceNotFoundException if the ingredient does not exist
     * @throws AccessDeniedException     if the user is not allowed to delete the ingredient
     */
    @Transactional
    public void delete(User currentUser, UUID id) {
        Ingredient ingredient = findDeletable(currentUser, id);
        ingredient.setHidden(true);
        ingredientRepository.save(ingredient);
    }

    /**
     * Makes a hidden ingredient visible again. Only administrators can perform this action.
     *
     * @param currentUser the currently authenticated user
     * @param id          the unique identifier of the ingredient to restore
     * @return the restored ingredient
     * @throws AccessDeniedException     if the user is not an administrator
     * @throws ResourceNotFoundException if the ingredient does not exist
     */
    @Transactional
    public IngredientResponse restore(User currentUser, UUID id) {
        requireAdmin(currentUser, "Only administrators can restore hidden ingredients");

        Ingredient ingredient = ingredientRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Ingredient not found"));

        ingredient.setHidden(false);
        Ingredient saved = ingredientRepository.save(ingredient);

        return toResponse(saved);
    }

    /**
     * Marks an ingredient as verified, which blocks it from being edited by regular users.
     * Only administrators can perform this action.
     *
     * @param currentUser the currently authenticated user
     * @param id          the unique identifier of the ingredient to verify
     * @return the verified ingredient
     * @throws AccessDeniedException     if the user is not an administrator
     * @throws ResourceNotFoundException if the ingredient does not exist
     */
    @Transactional
    public IngredientResponse verify(User currentUser, UUID id) {
        requireAdmin(currentUser, "Only administrators can verify ingredients");

        Ingredient ingredient = ingredientRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Ingredient not found"));

        ingredient.setVerified(true);
        Ingredient saved = ingredientRepository.save(ingredient);

        return toResponse(saved);
    }

    /** Throws an {@link AccessDeniedException} with the given message if the user is not an administrator. */
    private void requireAdmin(User currentUser, String message) {
        if (currentUser.getRole() != RoleEnum.ADMIN) {
            throw new AccessDeniedException(message);
        }
    }

    /** Loads an ingredient and checks that it is visible and that the user is allowed to edit it. */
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

    /** Loads an ingredient and checks that the user is allowed to delete it. */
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

    /** Copies all values from the request to the ingredient entity. */
    private void applyRequestToIngredient(Ingredient ingredient, IngredientRequest request) {
        ingredient.setBarcode(normalizeNullable(request.getBarcode()));
        ingredient.setName(request.resolveName());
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
        ingredient.setPackageWeightG(request.getPackageWeightG());
        ingredient.setServingWeightG(request.getServingWeightG());
        ingredient.setPieceWeightG(request.getPieceWeightG());
    }

    /** Trims an optional text and replaces blank values with null. */
    private String normalizeNullable(String value) {
        return (value != null && !value.isBlank()) ? value.trim() : null;
    }

    /** Converts an {@link Ingredient} entity to its response DTO. */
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
                .packageWeightG(ingredient.getPackageWeightG())
                .servingWeightG(ingredient.getServingWeightG())
                .pieceWeightG(ingredient.getPieceWeightG())
                .verified(ingredient.isVerified())
                .userId(ingredient.getUser() != null ? ingredient.getUser().getId() : null)
                .build();
    }
}