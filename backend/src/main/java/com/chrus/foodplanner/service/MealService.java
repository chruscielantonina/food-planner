package com.chrus.foodplanner.service;

import com.chrus.foodplanner.dto.*;
import com.chrus.foodplanner.exception.ResourceNotFoundException;
import com.chrus.foodplanner.model.*;
import com.chrus.foodplanner.repository.*;
import lombok.RequiredArgsConstructor;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.ArrayList;
import java.util.List;
import java.util.Set;
import java.util.UUID;
import java.util.stream.Collectors;

@Service
@RequiredArgsConstructor
public class MealService {

    private final MealRepository mealRepository;
    private final IngredientRepository ingredientRepository;
    private final TagRepository tagRepository;
    private final UserExclusionRepository userExclusionRepository;
    private final UserFavoriteMealRepository userFavoriteMealRepository;

    @Transactional(readOnly = true)
    public List<MealResponse> getAllMeals(User currentUser) {
        List<Meal> availableMeals = mealRepository.findAllAvailableForUser(currentUser);
        Set<UUID> favoriteIds = userFavoriteMealRepository.findAllMealIdsByUserId(currentUser.getId());

        return availableMeals.stream()
                .map(meal -> mapToResponse(meal, favoriteIds.contains(meal.getId())))
                .collect(Collectors.toList());
    }

    @Transactional
    public MealResponse createMeal(MealRequest request, User currentUser) {
        Meal meal = new Meal();
        meal.setName(request.resolveName());
        meal.setNameEn(normalizeNameEn(request.getNameEn()));
        meal.setRecipeSteps(normalizeRecipeSteps(request.getRecipeSteps()));
        meal.setDefaultServings(
                request.getDefaultServings() != null && request.getDefaultServings() > 0
                        ? request.getDefaultServings()
                        : 1
        );
        meal.setUser(currentUser);
        boolean isAdmin = currentUser.getRole().name().equals("ADMIN");
        meal.setPublic(isAdmin);
        meal.setCreatedAt(java.time.LocalDateTime.now());

        if (request.getParentMealId() != null) {
            meal.setParentMeal(mealRepository.getReferenceById(request.getParentMealId()));
        }

        if (request.getLeadingIngredientId() != null) {
            meal.setLeadingIngredient(ingredientRepository.getReferenceById(request.getLeadingIngredientId()));
        }

        if (request.getIngredients() != null) {
            List<MealIngredient> mealIngredients = request.getIngredients().stream()
                    .map(req -> {
                        MealIngredient mi = new MealIngredient();
                        mi.setMeal(meal);
                        mi.setIngredient(ingredientRepository.getReferenceById(req.getIngredientId()));
                        mi.setWeightG(req.getWeightG());
                        return mi;
                    }).collect(Collectors.toList());
            meal.setIngredients(mealIngredients);
        }

        if (request.getTagIds() != null) {
            List<MealTag> mealTags = request.getTagIds().stream()
                    .map(tagId -> {
                        MealTag mt = new MealTag();
                        mt.setMeal(meal);
                        mt.setTag(tagRepository.getReferenceById(tagId));
                        return mt;
                    }).collect(Collectors.toList());
            meal.setTags(mealTags);
        }

        Meal savedMeal = mealRepository.save(meal);
        return mapToResponse(savedMeal, false);
    }

    @Transactional
    public MealResponse addFavorite(UUID mealId, User currentUser) {
        Meal meal = mealRepository.findById(mealId)
                .orElseThrow(() -> new ResourceNotFoundException("Meal not found with ID: " + mealId));

        if (!meal.isPublic() && !meal.getUser().getId().equals(currentUser.getId())) {
            throw new AccessDeniedException("You do not have access to this meal");
        }

        if (!userFavoriteMealRepository.existsByUserIdAndMealId(currentUser.getId(), mealId)) {
            UserFavoriteMeal fav = new UserFavoriteMeal();
            fav.setUser(currentUser);
            fav.setMeal(meal);
            userFavoriteMealRepository.save(fav);
        }

        return mapToResponse(meal, true);
    }

    @Transactional
    public MealResponse removeFavorite(UUID mealId, User currentUser) {
        Meal meal = mealRepository.findById(mealId)
                .orElseThrow(() -> new ResourceNotFoundException("Meal not found with ID: " + mealId));

        userFavoriteMealRepository.deleteByUserIdAndMealId(currentUser.getId(), mealId);
        return mapToResponse(meal, false);
    }

    private MealResponse mapToResponse(Meal meal, boolean isFavorite) {
        return MealResponse.builder()
                .id(meal.getId())
                .userId(meal.getUser() != null ? meal.getUser().getId() : null)
                .name(meal.getName())
                .nameEn(meal.getNameEn())
                .defaultServings(meal.getDefaultServings())
                .isPublic(meal.isPublic())
                .isFavorite(isFavorite)
                .parentMealId(meal.getParentMeal() != null ? meal.getParentMeal().getId() : null)
                .leadingIngredientId(meal.getLeadingIngredient() != null ? meal.getLeadingIngredient().getId() : null)
                .leadingIngredientName(meal.getLeadingIngredient() != null ? meal.getLeadingIngredient().getName() : null)
                .leadingIngredientNameEn(meal.getLeadingIngredient() != null ? meal.getLeadingIngredient().getNameEn() : null)
                .createdAt(meal.getCreatedAt())

                .ingredients(meal.getIngredients() != null ? meal.getIngredients().stream()
                        .map(mi -> new MealIngredientResponse(
                                mi.getId(),
                                IngredientResponse.builder()
                                        .id(mi.getIngredient().getId())
                                        .name(mi.getIngredient().getName())
                                        .nameEn(mi.getIngredient().getNameEn())
                                        .brand(mi.getIngredient().getBrand())
                                        .calories100g(mi.getIngredient().getCalories100g())
                                        .protein100g(mi.getIngredient().getProtein100g())
                                        .fats100g(mi.getIngredient().getFats100g())
                                        .carbs100g(mi.getIngredient().getCarbs100g())
                                        .vitaminA100g(mi.getIngredient().getVitaminA100g())
                                        .vitaminC100g(mi.getIngredient().getVitaminC100g())
                                        .vitaminD100g(mi.getIngredient().getVitaminD100g())
                                        .vitaminE100g(mi.getIngredient().getVitaminE100g())
                                        .vitaminB12100g(mi.getIngredient().getVitaminB12100g())
                                        .packageWeightG(mi.getIngredient().getPackageWeightG())
                                        .servingWeightG(mi.getIngredient().getServingWeightG())
                                        .pieceWeightG(mi.getIngredient().getPieceWeightG())
                                        .verified(mi.getIngredient().isVerified())
                                        .build(),
                                mi.getWeightG()
                        )).collect(Collectors.toList()) : List.of())

                .tags(meal.getTags() != null ? meal.getTags().stream()
                        .map(mt -> new TagResponse(
                                mt.getTag().getId(),
                                mt.getTag().getName(),
                                mt.getTag().getNameEn()
                        )).collect(Collectors.toList()) : List.of())
                .recipeSteps(meal.getRecipeSteps() != null ? List.copyOf(meal.getRecipeSteps()) : List.of())
                .build();
    }

    /**
     * Trims the optional English name and stores blank values as null.
     */
    private String normalizeNameEn(String nameEn) {
        if (nameEn == null || nameEn.isBlank()) {
            return null;
        }
        return nameEn.trim();
    }

    /**
     * Trims recipe steps and drops blank ones, keeping the original order.
     */
    private List<String> normalizeRecipeSteps(List<String> steps) {
        if (steps == null) {
            return new ArrayList<>();
        }
        return steps.stream()
                .filter(step -> step != null && !step.isBlank())
                .map(String::trim)
                .collect(Collectors.toCollection(ArrayList::new));
    }

    @Transactional
    public MealResponse updateMeal(java.util.UUID id, MealRequest request, User currentUser) {
        Meal meal = mealRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Meal not found with ID: " + id));

        boolean isAdmin = currentUser.getRole().name().equals("ADMIN");
        if (!meal.getUser().getId().equals(currentUser.getId()) && !isAdmin) {
            throw new AccessDeniedException("You don't have permission to edit this meal");
        }

        meal.setName(request.resolveName());
        meal.setNameEn(normalizeNameEn(request.getNameEn()));

        if (meal.getRecipeSteps() == null) {
            meal.setRecipeSteps(new ArrayList<>());
        }
        meal.getRecipeSteps().clear();
        meal.getRecipeSteps().addAll(normalizeRecipeSteps(request.getRecipeSteps()));

        if (request.getDefaultServings() != null && request.getDefaultServings() > 0) {
            meal.setDefaultServings(request.getDefaultServings());
        }

        if (request.getParentMealId() != null) {
            meal.setParentMeal(mealRepository.getReferenceById(request.getParentMealId()));
        } else {
            meal.setParentMeal(null);
        }

        if (request.getLeadingIngredientId() != null) {
            meal.setLeadingIngredient(ingredientRepository.getReferenceById(request.getLeadingIngredientId()));
        } else {
            meal.setLeadingIngredient(null);
        }

        if (meal.getIngredients() != null) {
            meal.getIngredients().clear();
        }
        if (request.getIngredients() != null) {
            List<MealIngredient> newIngredients = request.getIngredients().stream()
                    .map(req -> {
                        MealIngredient mi = new MealIngredient();
                        mi.setMeal(meal);
                        mi.setIngredient(ingredientRepository.getReferenceById(req.getIngredientId()));
                        mi.setWeightG(req.getWeightG());
                        return mi;
                    }).collect(Collectors.toList());

            if (meal.getIngredients() != null) {
                meal.getIngredients().addAll(newIngredients);
            } else {
                meal.setIngredients(newIngredients);
            }
        }

        if (meal.getTags() != null) {
            meal.getTags().clear();
        }
        if (request.getTagIds() != null) {
            List<MealTag> newTags = request.getTagIds().stream()
                    .map(tagId -> {
                        MealTag mt = new MealTag();
                        mt.setMeal(meal);
                        mt.setTag(tagRepository.getReferenceById(tagId));
                        return mt;
                    }).collect(Collectors.toList());

            if (meal.getTags() != null) {
                meal.getTags().addAll(newTags);
            } else {
                meal.setTags(newTags);
            }
        }

        Meal updatedMeal = mealRepository.save(meal);
        boolean isFav = userFavoriteMealRepository.existsByUserIdAndMealId(currentUser.getId(), updatedMeal.getId());
        return mapToResponse(updatedMeal, isFav);
    }

    @Transactional
    public void deleteMeal(UUID id, User currentUser) {
        Meal meal = mealRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Meal not found with ID: " + id));

        boolean isAdmin = currentUser.getRole().name().equals("ADMIN");
        if (!meal.getUser().getId().equals(currentUser.getId()) && !isAdmin) {
            throw new AccessDeniedException("You don't have permission to delete this meal");
        }

        userFavoriteMealRepository.deleteAllByMealId(meal.getId());
        // Variants of this meal stay as regular meals; detach them explicitly so the delete
        // also works on databases created before parent_meal_id had ON DELETE SET NULL
        mealRepository.detachVariants(meal);
        mealRepository.delete(meal);
    }

    @Transactional
    public MealResponse publishMeal(UUID id, User currentUser) {
        Meal meal = mealRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Meal not found with ID: " + id));

        if (!meal.getUser().getId().equals(currentUser.getId())) {
            throw new AccessDeniedException("You don't have permission to publish this meal");
        }

        meal.setPublic(true);
        Meal savedMeal = mealRepository.save(meal);
        boolean isFav = userFavoriteMealRepository.existsByUserIdAndMealId(currentUser.getId(), savedMeal.getId());

        return mapToResponse(savedMeal, isFav);
    }

    @Transactional(readOnly = true)
    public List<MealResponse> searchMealsByName(String name, User currentUser) {
        List<Meal> foundMeals = mealRepository.searchAvailableByName(name, currentUser);
        Set<UUID> favoriteIds = userFavoriteMealRepository.findAllMealIdsByUserId(currentUser.getId());

        return foundMeals.stream()
                .map(meal -> mapToResponse(meal, favoriteIds.contains(meal.getId())))
                .collect(Collectors.toList());
    }

    @Transactional(readOnly = true)
    public List<MealResponse> filterMeals(List<UUID> tagIds, boolean filterExclusions, User currentUser) {
        List<Meal> meals = mealRepository.findAllAvailableForUser(currentUser);
        Set<UUID> favoriteIds = userFavoriteMealRepository.findAllMealIdsByUserId(currentUser.getId());

        if (tagIds != null && !tagIds.isEmpty()) {
            meals = meals.stream()
                    .filter(meal -> {
                        if (meal.getTags() == null || meal.getTags().isEmpty()) return false;
                        List<UUID> mealTagIds = meal.getTags().stream()
                                .map(mt -> mt.getTag().getId())
                                .toList();
                        return mealTagIds.containsAll(tagIds);
                    })
                    .collect(Collectors.toList());
        }

        if (filterExclusions) {
            List<UserExclusion> exclusions = userExclusionRepository.findAllByUser(currentUser);

            Set<UUID> excludedIngredientIds = exclusions.stream()
                    .filter(e -> e.getIngredient() != null)
                    .map(e -> e.getIngredient().getId())
                    .collect(Collectors.toSet());

            Set<UUID> excludedTagIds = exclusions.stream()
                    .filter(e -> e.getTag() != null)
                    .map(e -> e.getTag().getId())
                    .collect(Collectors.toSet());

            meals = meals.stream()
                    .filter(meal -> isMealAllowed(meal, excludedIngredientIds, excludedTagIds))
                    .collect(Collectors.toList());
        }

        return meals.stream()
                .map(meal -> mapToResponse(meal, favoriteIds.contains(meal.getId())))
                .collect(Collectors.toList());
    }

    private boolean isMealAllowed(Meal meal, Set<UUID> excludedIngredientIds, Set<UUID> excludedTagIds) {
        if (meal.getTags() != null) {
            boolean hasExcludedTag = meal.getTags().stream()
                    .anyMatch(mt -> excludedTagIds.contains(mt.getTag().getId()));
            if (hasExcludedTag) return false;
        }
        if (meal.getIngredients() != null) {
            boolean hasExcludedIngredient = meal.getIngredients().stream()
                    .anyMatch(mi -> excludedIngredientIds.contains(mi.getIngredient().getId()));
            if (hasExcludedIngredient) return false;
        }
        if (meal.getLeadingIngredient() != null) {
            return !excludedIngredientIds.contains(meal.getLeadingIngredient().getId());
        }
        return true;
    }

    @Transactional
    public MealResponse cloneMeal(UUID baseMealId, User currentUser) {
        Meal baseMeal = mealRepository.findById(baseMealId)
                .orElseThrow(() -> new ResourceNotFoundException("Meal not found with ID: " + baseMealId));

        if (!baseMeal.isPublic() && !baseMeal.getUser().getId().equals(currentUser.getId())) {
            throw new AccessDeniedException("You don't have permission to clone this meal");
        }

        Meal clonedMeal = new Meal();
        // The variant keeps the original names; the "Variant" badge marks it and the user can rename it
        clonedMeal.setName(baseMeal.getName());
        clonedMeal.setNameEn(baseMeal.getNameEn());
        clonedMeal.setRecipeSteps(baseMeal.getRecipeSteps() != null
                ? new ArrayList<>(baseMeal.getRecipeSteps())
                : new ArrayList<>());
        clonedMeal.setDefaultServings(baseMeal.getDefaultServings());
        clonedMeal.setUser(currentUser);
        clonedMeal.setPublic(false);
        clonedMeal.setCreatedAt(java.time.LocalDateTime.now());

        clonedMeal.setParentMeal(baseMeal);
        clonedMeal.setLeadingIngredient(baseMeal.getLeadingIngredient());

        if (baseMeal.getIngredients() != null) {
            List<MealIngredient> clonedIngredients = baseMeal.getIngredients().stream()
                    .map(mi -> {
                        MealIngredient newMi = new MealIngredient();
                        newMi.setMeal(clonedMeal);
                        newMi.setIngredient(mi.getIngredient());
                        newMi.setWeightG(mi.getWeightG());
                        return newMi;
                    }).collect(Collectors.toList());
            clonedMeal.setIngredients(clonedIngredients);
        }

        if (baseMeal.getTags() != null) {
            List<MealTag> clonedTags = baseMeal.getTags().stream()
                    .map(mt -> {
                        MealTag newMt = new MealTag();
                        newMt.setMeal(clonedMeal);
                        newMt.setTag(mt.getTag());
                        return newMt;
                    }).collect(Collectors.toList());
            clonedMeal.setTags(clonedTags);
        }

        Meal savedMeal = mealRepository.save(clonedMeal);
        return mapToResponse(savedMeal, false);
    }
}