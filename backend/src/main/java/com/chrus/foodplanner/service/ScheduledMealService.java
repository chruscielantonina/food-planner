package com.chrus.foodplanner.service;

import com.chrus.foodplanner.dto.ScheduledMealIngredientRequest;
import com.chrus.foodplanner.dto.ScheduledMealIngredientResponse;
import com.chrus.foodplanner.dto.ScheduledMealIngredientsResponse;
import com.chrus.foodplanner.dto.ScheduledMealRequest;
import com.chrus.foodplanner.dto.ScheduledMealResponse;
import com.chrus.foodplanner.dto.ScheduledMealUpdateRequest;
import com.chrus.foodplanner.exception.ResourceNotFoundException;
import com.chrus.foodplanner.model.*;
import com.chrus.foodplanner.repository.IngredientRepository;
import com.chrus.foodplanner.repository.MealPrepBatchRepository;
import com.chrus.foodplanner.repository.MealRepository;
import com.chrus.foodplanner.repository.ScheduledMealRepository;
import com.chrus.foodplanner.util.EntryIngredients;
import com.chrus.foodplanner.util.PrepDay;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDate;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.stream.Collectors;

/**
 * Service responsible for the entries of the calendar and the diary.
 * An entry is a meal or a single ingredient planned for a given day, and it appears in the diary once it is eaten.
 * The service keeps the related data consistent: servings left in meal prep batches
 * and products taken from the pantry.
 */
@Service
@RequiredArgsConstructor
public class ScheduledMealService {

    /** Amounts closer than this (in grams) are treated as equal when comparing with the recipe. */
    private static final double GRAMS_TOLERANCE = 0.05;

    /** Provides access to the schedule entries. */
    private final ScheduledMealRepository scheduledMealRepository;

    /** Used to find the meals added to the schedule. */
    private final MealRepository mealRepository;

    /** Used to find the ingredients added to the schedule or to the entry's own ingredient list. */
    private final IngredientRepository ingredientRepository;

    /** Used to update the number of servings left in a batch. */
    private final MealPrepBatchRepository mealPrepBatchRepository;

    /** Gives products back to the pantry when an entry leaves the diary. */
    private final PantryConsumptionService pantryConsumptionService;

    /**
     * Retrieves the user's entries for a single day.
     *
     * @param date        the day to retrieve
     * @param currentUser the currently authenticated user
     * @return a list of entries in the order in which they were added
     */
    @Transactional(readOnly = true)
    public List<ScheduledMealResponse> getScheduleForDate(LocalDate date, User currentUser) {
        return scheduledMealRepository
                .findByUserIdAndScheduledDateOrderByCreatedAtAsc(currentUser.getId(), date)
                .stream()
                .map(this::mapToResponse)
                .collect(Collectors.toList());
    }

    /**
     * Retrieves the user's entries for a date range.
     *
     * @param from        the first day of the range (inclusive)
     * @param to          the last day of the range (inclusive)
     * @param currentUser the currently authenticated user
     * @return a list of entries sorted by date
     */
    @Transactional(readOnly = true)
    public List<ScheduledMealResponse> getScheduleForRange(LocalDate from, LocalDate to, User currentUser) {
        return scheduledMealRepository
                .findByUserIdAndScheduledDateBetweenOrderByScheduledDateAscCreatedAtAsc(currentUser.getId(), from, to)
                .stream()
                .map(this::mapToResponse)
                .collect(Collectors.toList());
    }

    /**
     * Returns the ingredients an entry uses together with its meal's recipe.
     *
     * @param id          the unique identifier of the entry
     * @param currentUser the currently authenticated user
     * @return the current ingredients of the entry, the original recipe and its steps
     * @throws ResourceNotFoundException if the entry does not exist or belongs to another user
     * @throws IllegalArgumentException  if the entry is a single ingredient, not a meal
     */
    @Transactional(readOnly = true)
    public ScheduledMealIngredientsResponse getIngredients(UUID id, User currentUser) {
        ScheduledMeal entry = scheduledMealRepository.findByIdAndUserId(id, currentUser.getId())
                .orElseThrow(() -> new ResourceNotFoundException("Scheduled meal not found: " + id));
        if (entry.getMeal() == null) {
            throw new IllegalArgumentException("Only a meal entry has ingredients.");
        }

        return ScheduledMealIngredientsResponse.builder()
                .scheduledMealId(entry.getId())
                .servings(entry.getServings())
                .ingredientsChanged(entry.hasCustomIngredients())
                .editable(entry.getBatch() == null)
                .ingredients(mapIngredients(EntryIngredients.forEntry(entry)))
                .recipe(mapIngredients(EntryIngredients.forRecipe(entry.getMeal())))
                .recipeSteps(entry.getMeal().getRecipeSteps() != null
                        ? List.copyOf(entry.getMeal().getRecipeSteps())
                        : List.of())
                .build();
    }

    /**
     * Adds a meal or a single ingredient to the calendar or directly to the diary.
     * A meal can be added with its own list of ingredients, which does not change the recipe.
     *
     * @param request     the data of the new entry
     * @param currentUser the currently authenticated user
     * @return the created entry
     * @throws IllegalArgumentException  if both or neither of the meal and ingredient are given,
     *                                   or the ingredient list is invalid
     * @throws ResourceNotFoundException if the meal or ingredient does not exist or is not available
     */
    @Transactional
    public ScheduledMealResponse createScheduledMeal(ScheduledMealRequest request, User currentUser) {
        boolean hasMeal = request.getMealId() != null;
        boolean hasIngredient = request.getIngredientId() != null;

        if (hasMeal == hasIngredient) {
            throw new IllegalArgumentException("Provide either mealId or ingredientId, not both.");
        }

        ScheduledMeal entry = new ScheduledMeal();
        entry.setUser(currentUser);
        entry.setScheduledDate(request.getScheduledDate());
        entry.setScheduledTime(request.getScheduledTime());
        entry.setMealType(request.getMealType());
        entry.setServings(request.getServings());
        entry.setEaten(request.isAddedInDiary());
        entry.setPrepDay(false);
        entry.setAddedInDiary(request.isAddedInDiary());

        if (hasMeal) {
            entry.setMeal(findAccessibleMeal(request.getMealId(), currentUser));
            if (request.getIngredients() != null) {
                applyCustomIngredients(entry, request.getIngredients());
            }
        } else {
            entry.setIngredient(findVisibleIngredient(request.getIngredientId()));
        }

        ScheduledMeal saved = scheduledMealRepository.save(entry);
        return mapToResponse(saved);
    }

    /**
     * Partially updates an entry; fields that are null in the request stay unchanged.
     * It is also used to move an entry between the calendar and the diary. Changing the meal detaches the entry
     * from its batch, and leaving the diary gives the used products back to the pantry.
     * After a change to a batch entry, the day of cooking is chosen again.
     *
     * @param id          the unique identifier of the entry to update
     * @param request     the fields to change
     * @param currentUser the currently authenticated user
     * @return the updated entry
     * @throws ResourceNotFoundException if the entry, meal or ingredient does not exist or is not available
     * @throws IllegalArgumentException  if the requested change is not allowed for this entry
     */
    @Transactional
    public ScheduledMealResponse updateScheduledMeal(UUID id, ScheduledMealUpdateRequest request, User currentUser) {
        ScheduledMeal entry = scheduledMealRepository.findByIdAndUserId(id, currentUser.getId())
                .orElseThrow(() -> new ResourceNotFoundException("Scheduled meal not found: " + id));
        MealPrepBatch originalBatch = entry.getBatch();

        if (request.getMealId() != null && request.getIngredientId() != null) {
            throw new IllegalArgumentException("Provide either mealId or ingredientId, not both.");
        }

        if (request.getMealId() != null || request.getIngredientId() != null) {
            if (entry.getBatch() != null) {
                MealPrepBatch batch = entry.getBatch();
                double restored = Math.min(batch.getTotalServings(),
                        batch.getRemainingServings() + entry.getServings() + entry.getOthersServings());
                batch.setRemainingServings(round1(restored));
                mealPrepBatchRepository.save(batch);
                entry.setBatch(null);
                entry.setPrepDay(false);
                entry.setOthersServings(0);
            }

            entry.getCustomIngredients().clear();
            if (request.getMealId() != null) {
                entry.setMeal(findAccessibleMeal(request.getMealId(), currentUser));
                entry.setIngredient(null);
            } else {
                entry.setIngredient(findVisibleIngredient(request.getIngredientId()));
                entry.setMeal(null);
            }
        }

        if (request.getServings() != null) {
            double diff = request.getServings() - entry.getServings();
            if (entry.getBatch() != null && diff != 0) {
                MealPrepBatch batch = entry.getBatch();
                double nextRemaining = batch.getRemainingServings() - diff;
                if (nextRemaining < 0) {
                    throw new IllegalArgumentException("Not enough remaining servings in this batch.");
                }
                batch.setRemainingServings(round1(nextRemaining));
                mealPrepBatchRepository.save(batch);
            }
            entry.setServings(request.getServings());
        }

        if (Boolean.TRUE.equals(request.getResetIngredients())) {
            entry.getCustomIngredients().clear();
        } else if (request.getIngredients() != null) {
            applyCustomIngredients(entry, request.getIngredients());
        }

        if (request.getIsEaten() != null) {
            if (entry.isAddedInDiary() && !request.getIsEaten()) {
                throw new IllegalArgumentException("An entry added in the diary cannot be moved back to the calendar.");
            }
            if (entry.isEaten() && !request.getIsEaten()) {
                pantryConsumptionService.restore(entry);
            }
            entry.setEaten(request.getIsEaten());
        }
        if (request.getMealType() != null) {
            entry.setMealType(request.getMealType());
        }
        if (request.getScheduledDate() != null) {
            entry.setScheduledDate(request.getScheduledDate());
        }
        if (Boolean.TRUE.equals(request.getClearScheduledTime())) {
            entry.setScheduledTime(null);
        } else if (request.getScheduledTime() != null) {
            entry.setScheduledTime(request.getScheduledTime());
        }

        ScheduledMeal updated = scheduledMealRepository.save(entry);
        if (originalBatch != null) {
            refreshPrepDay(originalBatch, currentUser);
        }
        return mapToResponse(updated);
    }

    /**
     * Deletes an entry. Its servings return to the batch and the used products return to the pantry.
     * If it was the day of cooking, another entry of the batch takes over this role.
     *
     * @param id          the unique identifier of the entry to delete
     * @param currentUser the currently authenticated user
     * @throws ResourceNotFoundException if the entry does not exist or belongs to another user
     */
    @Transactional
    public void deleteScheduledMeal(UUID id, User currentUser) {
        ScheduledMeal entry = scheduledMealRepository.findByIdAndUserId(id, currentUser.getId())
                .orElseThrow(() -> new ResourceNotFoundException("Scheduled meal not found: " + id));

        releaseResources(entry);
        scheduledMealRepository.delete(entry);
        if (entry.getBatch() != null) {
            refreshPrepDay(entry.getBatch(), currentUser);
        }
    }

    /**
     * Chooses the day of cooking again after the entries of a batch have changed.
     *
     * @param batch       the meal prep batch whose entries were added, changed or deleted
     * @param currentUser the owner of the batch
     */
    @Transactional
    public void refreshPrepDay(MealPrepBatch batch, User currentUser) {
        List<ScheduledMeal> entries = scheduledMealRepository.findByBatchIdAndUserId(batch.getId(), currentUser.getId());
        PrepDay.mark(entries);
        scheduledMealRepository.saveAll(entries);
    }

    /**
     * Gives back everything an entry uses before it is removed from the schedule:
     * its servings return to the meal prep batch and the products taken for it return to the pantry.
     *
     * @param entry the schedule entry that is about to be removed
     */
    @Transactional
    public void releaseResources(ScheduledMeal entry) {
        if (entry.getBatch() != null) {
            MealPrepBatch batch = entry.getBatch();
            double restored = Math.min(batch.getTotalServings(),
                    batch.getRemainingServings() + entry.getServings() + entry.getOthersServings());
            batch.setRemainingServings(round1(restored));
            mealPrepBatchRepository.save(batch);
        }

        pantryConsumptionService.restore(entry);
    }

    /**
     * Converts an entry to its response DTO and calculates the nutritional values for the planned amount.
     *
     * @param entry the schedule entry to convert
     * @return the populated {@link ScheduledMealResponse}
     */
    public ScheduledMealResponse mapToResponse(ScheduledMeal entry) {
        double calories = 0;
        double protein = 0;
        double fats = 0;
        double carbs = 0;
        String name;
        String nameEn;
        String unit;

        if (entry.getMeal() != null) {
            Meal meal = entry.getMeal();
            name = meal.getName();
            nameEn = meal.getNameEn();
            unit = "portion";

            for (EntryIngredients.Item item : EntryIngredients.forEntry(entry)) {
                Ingredient ing = item.ingredient();
                double ingFactor = (item.gramsPerServing() / 100.0) * entry.getServings();
                calories += safe(ing.getCalories100g()) * ingFactor;
                protein += safe(ing.getProtein100g()) * ingFactor;
                fats += safe(ing.getFats100g()) * ingFactor;
                carbs += safe(ing.getCarbs100g()) * ingFactor;
            }
        } else {
            Ingredient ing = entry.getIngredient();
            name = ing.getName();
            nameEn = ing.getNameEn();
            unit = "g";

            double factor = entry.getServings() / 100.0;
            calories = safe(ing.getCalories100g()) * factor;
            protein = safe(ing.getProtein100g()) * factor;
            fats = safe(ing.getFats100g()) * factor;
            carbs = safe(ing.getCarbs100g()) * factor;
        }

        return ScheduledMealResponse.builder()
                .id(entry.getId())
                .mealId(entry.getMeal() != null ? entry.getMeal().getId() : null)
                .ingredientId(entry.getIngredient() != null ? entry.getIngredient().getId() : null)
                .batchId(entry.getBatch() != null ? entry.getBatch().getId() : null)
                .name(name)
                .nameEn(nameEn)
                .unit(unit)
                .scheduledDate(entry.getScheduledDate())
                .scheduledTime(entry.getScheduledTime())
                .mealType(entry.getMealType())
                .servings(entry.getServings())
                .othersServings(entry.getOthersServings())
                .isEaten(entry.isEaten())
                .isPrepDay(entry.isPrepDay())
                .addedInDiary(entry.isAddedInDiary())
                .ingredientsChanged(entry.hasCustomIngredients())
                .calories(Math.round(calories))
                .protein(round1(protein))
                .fats(round1(fats))
                .carbs(round1(carbs))
                .build();
    }

    /**
     * Replaces the ingredients of one entry. A list equal to the recipe is not stored,
     * so the entry simply goes back to using the recipe.
     *
     * @param entry     the entry whose ingredients are changed
     * @param requested the new ingredients with grams per serving
     * @throws IllegalArgumentException if the list is invalid or the entry's ingredients cannot be changed
     */
    private void applyCustomIngredients(ScheduledMeal entry, List<ScheduledMealIngredientRequest> requested) {
        if (entry.getMeal() == null) {
            throw new IllegalArgumentException("Only a meal entry has ingredients.");
        }
        if (entry.getBatch() != null) {
            throw new IllegalArgumentException("Ingredients of a meal prep portion cannot be changed.");
        }
        if (requested.isEmpty()) {
            throw new IllegalArgumentException("A meal needs at least one ingredient.");
        }

        Map<UUID, Ingredient> knownIngredients = new HashMap<>();
        for (EntryIngredients.Item item : EntryIngredients.forRecipe(entry.getMeal())) {
            knownIngredients.put(item.ingredient().getId(), item.ingredient());
        }
        for (EntryIngredients.Item item : EntryIngredients.forEntry(entry)) {
            knownIngredients.put(item.ingredient().getId(), item.ingredient());
        }

        Set<UUID> seen = new HashSet<>();
        List<EntryIngredients.Item> items = new ArrayList<>();
        for (ScheduledMealIngredientRequest req : requested) {
            if (!seen.add(req.getIngredientId())) {
                throw new IllegalArgumentException("Each ingredient can be listed only once.");
            }
            Ingredient ingredient = knownIngredients.get(req.getIngredientId());
            if (ingredient == null) {
                ingredient = findVisibleIngredient(req.getIngredientId());
            }
            items.add(new EntryIngredients.Item(ingredient, req.getGramsPerServing()));
        }

        entry.getCustomIngredients().clear();
        if (sameAsRecipe(items, EntryIngredients.forRecipe(entry.getMeal()))) {
            return;
        }
        int position = 0;
        for (EntryIngredients.Item item : items) {
            ScheduledMealIngredient smi = new ScheduledMealIngredient();
            smi.setScheduledMeal(entry);
            smi.setIngredient(item.ingredient());
            smi.setGramsPerServing(item.gramsPerServing());
            smi.setPosition(position++);
            entry.getCustomIngredients().add(smi);
        }
    }

    /** Checks whether both lists have the same ingredients in the same amounts (order does not matter). */
    private boolean sameAsRecipe(List<EntryIngredients.Item> items, List<EntryIngredients.Item> recipe) {
        Map<UUID, Double> recipeGrams = new HashMap<>();
        for (EntryIngredients.Item item : recipe) {
            recipeGrams.merge(item.ingredient().getId(), item.gramsPerServing(), Double::sum);
        }
        if (recipeGrams.size() != items.size()) {
            return false;
        }
        for (EntryIngredients.Item item : items) {
            Double grams = recipeGrams.get(item.ingredient().getId());
            if (grams == null || Math.abs(grams - item.gramsPerServing()) > GRAMS_TOLERANCE) {
                return false;
            }
        }
        return true;
    }

    /** Converts ingredients to response DTOs with their amounts and nutritional values. */
    private List<ScheduledMealIngredientResponse> mapIngredients(List<EntryIngredients.Item> items) {
        return items.stream()
                .map(item -> {
                    Ingredient ing = item.ingredient();
                    return ScheduledMealIngredientResponse.builder()
                            .ingredientId(ing.getId())
                            .name(ing.getName())
                            .nameEn(ing.getNameEn())
                            .gramsPerServing(item.gramsPerServing())
                            .calories100g(safe(ing.getCalories100g()))
                            .protein100g(safe(ing.getProtein100g()))
                            .fats100g(safe(ing.getFats100g()))
                            .carbs100g(safe(ing.getCarbs100g()))
                            .pieceWeightG(ing.getPieceWeightG())
                            .build();
                })
                .collect(Collectors.toList());
    }

    /**
     * Loads a meal the user is allowed to schedule: a public meal or one of their own.
     * Another user's private meal is reported as not found, so its existence is not revealed.
     */
    private Meal findAccessibleMeal(UUID mealId, User currentUser) {
        return mealRepository.findById(mealId)
                .filter(meal -> meal.isPublic()
                        || (meal.getUser() != null && meal.getUser().getId().equals(currentUser.getId())))
                .orElseThrow(() -> new ResourceNotFoundException("Meal not found: " + mealId));
    }

    /**
     * Loads an ingredient that can be scheduled; hidden (soft-deleted) ingredients are rejected.
     */
    private Ingredient findVisibleIngredient(UUID ingredientId) {
        return ingredientRepository.findById(ingredientId)
                .filter(ingredient -> !ingredient.isHidden())
                .orElseThrow(() -> new ResourceNotFoundException("Ingredient not found: " + ingredientId));
    }

    /** Returns the given value, or 0 when it is null, so missing nutrition data does not break calculations. */
    private double safe(Double value) {
        return value != null ? value : 0.0;
    }

    /** Rounds a value to one decimal place. */
    private double round1(double value) {
        return Math.round(value * 10.0) / 10.0;
    }
}
