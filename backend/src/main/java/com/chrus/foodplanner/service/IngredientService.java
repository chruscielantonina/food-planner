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

    @Transactional(readOnly = true)
    public List<IngredientResponse> getIngredients() {
        return ingredientRepository.findAllByHiddenFalseOrderByVerifiedDesc()
                .stream()
                .map(this::toResponse)
                .toList();
    }

    @Transactional(readOnly = true)
    public List<IngredientResponse> getHiddenIngredients(User currentUser) {
        requireAdmin(currentUser, "Only administrators can browse hidden ingredients");

        return ingredientRepository.findAllByHiddenTrueOrderByNameAsc()
                .stream()
                .map(this::toResponse)
                .toList();
    }

    @Transactional(readOnly = true)
    public List<IngredientResponse> searchByName(String query) {
        return ingredientRepository.searchVisible(query)
                .stream()
                .map(this::toResponse)
                .toList();
    }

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

    @Transactional
    public IngredientResponse update(User currentUser, UUID id, IngredientRequest request) {
        Ingredient ingredient = findEditable(currentUser, id);
        applyRequestToIngredient(ingredient, request);

        Ingredient saved = ingredientRepository.save(ingredient);
        return toResponse(saved);
    }

    @Transactional
    public void delete(User currentUser, UUID id) {
        Ingredient ingredient = findDeletable(currentUser, id);
        ingredient.setHidden(true);
        ingredientRepository.save(ingredient);
    }

    @Transactional
    public IngredientResponse restore(User currentUser, UUID id) {
        requireAdmin(currentUser, "Only administrators can restore hidden ingredients");

        Ingredient ingredient = ingredientRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Ingredient not found"));

        ingredient.setHidden(false);
        Ingredient saved = ingredientRepository.save(ingredient);

        return toResponse(saved);
    }

    @Transactional
    public IngredientResponse verify(User currentUser, UUID id) {
        requireAdmin(currentUser, "Only administrators can verify ingredients");

        Ingredient ingredient = ingredientRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Ingredient not found"));

        ingredient.setVerified(true);
        Ingredient saved = ingredientRepository.save(ingredient);

        return toResponse(saved);
    }

    private void requireAdmin(User currentUser, String message) {
        if (currentUser.getRole() != RoleEnum.ADMIN) {
            throw new AccessDeniedException(message);
        }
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
                .packageWeightG(ingredient.getPackageWeightG())
                .servingWeightG(ingredient.getServingWeightG())
                .pieceWeightG(ingredient.getPieceWeightG())
                .verified(ingredient.isVerified())
                .userId(ingredient.getUser() != null ? ingredient.getUser().getId() : null)
                .build();
    }
}