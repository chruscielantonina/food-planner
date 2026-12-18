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

@Service
@RequiredArgsConstructor
public class ScheduledMealService {

    /** Amounts closer than this (in grams) are treated as equal when comparing with the recipe */
    private static final double GRAMS_TOLERANCE = 0.05;

    private final ScheduledMealRepository scheduledMealRepository;
    private final MealRepository mealRepository;
    private final IngredientRepository ingredientRepository;
    private final MealPrepBatchRepository mealPrepBatchRepository;
    private final PantryConsumptionService pantryConsumptionService;

    @Transactional(readOnly = true)
    public List<ScheduledMealResponse> getScheduleForDate(LocalDate date, User currentUser) {
        return scheduledMealRepository
                .findByUserIdAndScheduledDateOrderByCreatedAtAsc(currentUser.getId(), date)
                .stream()
                .map(this::mapToResponse)
                .collect(Collectors.toList());
    }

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

    @Transactional
    public ScheduledMealResponse updateScheduledMeal(UUID id, ScheduledMealUpdateRequest request, User currentUser) {
        ScheduledMeal entry = scheduledMealRepository.findByIdAndUserId(id, currentUser.getId())
                .orElseThrow(() -> new ResourceNotFoundException("Scheduled meal not found: " + id));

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

            // Changes made to the previous meal's ingredients do not apply to the new one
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
                // Leaving the diary gives back what the meal took from the pantry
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
        return mapToResponse(updated);
    }

    @Transactional
    public void deleteScheduledMeal(UUID id, User currentUser) {
        ScheduledMeal entry = scheduledMealRepository.findByIdAndUserId(id, currentUser.getId())
                .orElseThrow(() -> new ResourceNotFoundException("Scheduled meal not found: " + id));

        if (entry.getBatch() != null) {
            MealPrepBatch batch = entry.getBatch();
            double restored = Math.min(batch.getTotalServings(),
                    batch.getRemainingServings() + entry.getServings() + entry.getOthersServings());
            batch.setRemainingServings(round1(restored));
            mealPrepBatchRepository.save(batch);
        }

        pantryConsumptionService.restore(entry);
        scheduledMealRepository.delete(entry);
    }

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

        // Ingredients already used by the entry stay allowed even if they were hidden since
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

    /**
     * True when both lists have the same ingredients in the same amounts (order does not matter).
     */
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

    private double safe(Double value) {
        return value != null ? value : 0.0;
    }

    private double round1(double value) {
        return Math.round(value * 10.0) / 10.0;
    }
}
