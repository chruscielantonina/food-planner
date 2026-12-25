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

/**
 * Service responsible for managing meals, including creating, editing, publishing and deleting them.
 * Users can browse public meals and their own private ones, filter them by tags and exclusions,
 * mark them as favorites and create their own variants of existing meals.
 */
@Service
@RequiredArgsConstructor
public class MealService {

    /** Provides access to the meals stored in the database. */
    private final MealRepository mealRepository;

    /** Used to link ingredients to meals. */
    private final IngredientRepository ingredientRepository;

    /** Used to link tags to meals. */
    private final TagRepository tagRepository;

    /** Provides the exclusions of the user when meals are filtered. */
    private final UserExclusionRepository userExclusionRepository;

    /** Provides access to the favorite meals of users. */
    private final UserFavoriteMealRepository userFavoriteMealRepository;

    /**
     * Retrieves all meals available to the user: public ones and their own.
     *
     * @param currentUser the currently authenticated user
     * @return a list of available meals with the favorite ones marked
     */
    @Transactional(readOnly = true)
    public List<MealResponse> getAllMeals(User currentUser) {
        List<Meal> availableMeals = mealRepository.findAllAvailableForUser(currentUser);
        Set<UUID> favoriteIds = userFavoriteMealRepository.findAllMealIdsByUserId(currentUser.getId());

        return availableMeals.stream()
                .map(meal -> mapToResponse(meal, favoriteIds.contains(meal.getId())))
                .collect(Collectors.toList());
    }

    /**
     * Creates a new meal together with its ingredients, tags and recipe steps.
     * Meals created by an administrator are public right away, others are private.
     *
     * @param request     the data of the new meal
     * @param currentUser the currently authenticated user
     * @return the created meal
     */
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

    /**
     * Adds a meal to the user's favorites. Nothing changes if it has already been added.
     *
     * @param mealId      the unique identifier of the meal
     * @param currentUser the currently authenticated user
     * @return the meal marked as a favorite
     * @throws ResourceNotFoundException if the meal does not exist
     * @throws AccessDeniedException     if the meal is private and belongs to another user
     */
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

    /**
     * Removes a meal from the user's favorites.
     *
     * @param mealId      the unique identifier of the meal
     * @param currentUser the currently authenticated user
     * @return the meal no longer marked as a favorite
     * @throws ResourceNotFoundException if the meal does not exist
     * @throws AccessDeniedException     if the meal is private and belongs to another user
     */
    @Transactional
    public MealResponse removeFavorite(UUID mealId, User currentUser) {
        Meal meal = mealRepository.findById(mealId)
                .orElseThrow(() -> new ResourceNotFoundException("Meal not found with ID: " + mealId));

        if (!meal.isPublic() && !meal.getUser().getId().equals(currentUser.getId())) {
            throw new AccessDeniedException("You do not have access to this meal");
        }

        userFavoriteMealRepository.deleteByUserIdAndMealId(currentUser.getId(), mealId);
        return mapToResponse(meal, false);
    }

    /** Converts a {@link Meal} entity with its ingredients, tags and recipe steps to the response DTO. */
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

    /**
     * Replaces the data of an existing meal, including its ingredients, tags and recipe steps.
     * Only the owner of the meal and administrators can edit it.
     *
     * @param id          the unique identifier of the meal to update
     * @param request     the new data of the meal
     * @param currentUser the currently authenticated user
     * @return the updated meal
     * @throws ResourceNotFoundException if the meal does not exist
     * @throws AccessDeniedException     if the user is not allowed to edit the meal
     */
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

    /**
     * Permanently deletes a meal and removes it from the favorites of all users.
     * Its variants stay in the database as regular meals. Only the owner and administrators can delete it.
     *
     * @param id          the unique identifier of the meal to delete
     * @param currentUser the currently authenticated user
     * @throws ResourceNotFoundException if the meal does not exist
     * @throws AccessDeniedException     if the user is not allowed to delete the meal
     */
    @Transactional
    public void deleteMeal(UUID id, User currentUser) {
        Meal meal = mealRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Meal not found with ID: " + id));

        boolean isAdmin = currentUser.getRole().name().equals("ADMIN");
        if (!meal.getUser().getId().equals(currentUser.getId()) && !isAdmin) {
            throw new AccessDeniedException("You don't have permission to delete this meal");
        }

        userFavoriteMealRepository.deleteAllByMealId(meal.getId());
        mealRepository.detachVariants(meal);
        mealRepository.delete(meal);
    }

    /**
     * Makes a private meal public, so that all users can see it. Only the owner can publish it.
     *
     * @param id          the unique identifier of the meal to publish
     * @param currentUser the currently authenticated user
     * @return the published meal
     * @throws ResourceNotFoundException if the meal does not exist
     * @throws AccessDeniedException     if the meal belongs to another user
     */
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

    /**
     * Searches the meals available to the user by name.
     *
     * @param name        the text to search for
     * @param currentUser the currently authenticated user
     * @return a list of matching meals
     */
    @Transactional(readOnly = true)
    public List<MealResponse> searchMealsByName(String name, User currentUser) {
        List<Meal> foundMeals = mealRepository.searchAvailableByName(name, currentUser);
        Set<UUID> favoriteIds = userFavoriteMealRepository.findAllMealIdsByUserId(currentUser.getId());

        return foundMeals.stream()
                .map(meal -> mapToResponse(meal, favoriteIds.contains(meal.getId())))
                .collect(Collectors.toList());
    }

    /**
     * Filters the meals available to the user by tags and, optionally, by their dietary exclusions.
     *
     * @param tagIds           the tags a meal must have (all of them), or null to skip this filter
     * @param filterExclusions whether to leave out meals with excluded ingredients or tags
     * @param currentUser      the currently authenticated user
     * @return a list of matching meals
     */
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

    /** Checks that a meal contains none of the excluded tags or ingredients, including its leading ingredient. */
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

    /**
     * Creates a private variant of an existing meal, which the user can then edit.
     * The copy contains the same ingredients, tags and recipe steps and stays linked to the original meal.
     *
     * @param baseMealId  the unique identifier of the meal to copy
     * @param currentUser the currently authenticated user
     * @return the created variant
     * @throws ResourceNotFoundException if the meal does not exist
     * @throws AccessDeniedException     if the meal is private and belongs to another user
     */
    @Transactional
    public MealResponse cloneMeal(UUID baseMealId, User currentUser) {
        Meal baseMeal = mealRepository.findById(baseMealId)
                .orElseThrow(() -> new ResourceNotFoundException("Meal not found with ID: " + baseMealId));

        if (!baseMeal.isPublic() && !baseMeal.getUser().getId().equals(currentUser.getId())) {
            throw new AccessDeniedException("You don't have permission to clone this meal");
        }

        Meal clonedMeal = new Meal();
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