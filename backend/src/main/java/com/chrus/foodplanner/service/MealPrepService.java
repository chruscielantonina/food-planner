package com.chrus.foodplanner.service;

import com.chrus.foodplanner.dto.MealPrepAssignRequest;
import com.chrus.foodplanner.dto.MealPrepBatchResponse;
import com.chrus.foodplanner.dto.MealPrepRequest;
import com.chrus.foodplanner.dto.ScheduledMealResponse;
import com.chrus.foodplanner.exception.ResourceNotFoundException;
import com.chrus.foodplanner.model.*;
import com.chrus.foodplanner.repository.MealPrepBatchRepository;
import com.chrus.foodplanner.repository.MealRepository;
import com.chrus.foodplanner.repository.ScheduledMealRepository;
import com.chrus.foodplanner.util.PrepDay;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import java.util.stream.Collectors;

/**
 * Service responsible for meal prep, that is, cooking a larger number of servings at once.
 * Servings from a batch can be spread over several days or given to other people,
 * and those not assigned yet can be added to the schedule later.
 */
@Service
@RequiredArgsConstructor
public class MealPrepService {

    /** Provides access to the batches of cooked meals. */
    private final MealPrepBatchRepository mealPrepBatchRepository;

    /** Used to save and find the schedule entries linked to a batch. */
    private final ScheduledMealRepository scheduledMealRepository;

    /** Used to find the meal being cooked. */
    private final MealRepository mealRepository;

    /** Converts schedule entries to response DTOs. */
    private final ScheduledMealService scheduledMealService;

    /** Gives products back to the pantry when the entries of a batch are deleted. */
    private final PantryConsumptionService pantryConsumptionService;

    /**
     * Creates a batch and adds its servings to the schedule in the given slots.
     * The earliest slot is marked as the day of cooking, and the unassigned servings stay available for later.
     *
     * @param request     the meal, cooking date, number of servings and slots to fill
     * @param currentUser the currently authenticated user
     * @return the created batch with its schedule entries
     * @throws ResourceNotFoundException if the meal does not exist or is not available to the user
     * @throws IllegalArgumentException  if a slot has no servings or more servings are assigned than cooked
     */
    @Transactional
    public MealPrepBatchResponse createBatch(MealPrepRequest request, User currentUser) {
        Meal meal = mealRepository.findAllAvailableForUser(currentUser).stream()
                .filter(m -> m.getId().equals(request.getMealId()))
                .findFirst()
                .orElseThrow(() -> new ResourceNotFoundException("Meal not found: " + request.getMealId()));

        List<MealPrepRequest.BatchScheduleSlot> slots =
                request.getScheduleSlots() != null ? request.getScheduleSlots() : List.of();

        for (MealPrepRequest.BatchScheduleSlot slot : slots) {
            if (slot.getServings() + slot.getOthersServings() <= 0) {
                throw new IllegalArgumentException("Each scheduled meal needs at least one serving.");
            }
        }

        double assignedServings = slots.stream()
                .mapToDouble(slot -> slot.getServings() + slot.getOthersServings())
                .sum();

        if (assignedServings > request.getTotalServings()) {
            throw new IllegalArgumentException("Assigned servings exceed total cooked servings.");
        }

        MealPrepBatch batch = new MealPrepBatch();
        batch.setUser(currentUser);
        batch.setMeal(meal);
        batch.setCookedDate(request.getCookedDate());
        batch.setTotalServings(request.getTotalServings());
        batch.setRemainingServings(round1(request.getTotalServings() - assignedServings));

        MealPrepBatch savedBatch = mealPrepBatchRepository.save(batch);

        List<ScheduledMeal> createdEntries = new ArrayList<>();
        for (MealPrepRequest.BatchScheduleSlot slot : slots) {
            ScheduledMeal entry = new ScheduledMeal();
            entry.setUser(currentUser);
            entry.setMeal(meal);
            entry.setBatch(savedBatch);
            entry.setScheduledDate(slot.getScheduledDate());
            entry.setScheduledTime(slot.getScheduledTime());
            entry.setMealType(slot.getMealType());
            entry.setServings(slot.getServings());
            entry.setOthersServings(slot.getOthersServings());
            entry.setEaten(false);
            createdEntries.add(entry);
        }
        PrepDay.mark(createdEntries);

        List<ScheduledMeal> savedEntries = scheduledMealRepository.saveAll(createdEntries);
        return mapToResponse(savedBatch, savedEntries);
    }

    /**
     * Retrieves the user's batches that still have servings to assign, with the newest ones first.
     *
     * @param currentUser the currently authenticated user
     * @return a list of active batches
     */
    @Transactional(readOnly = true)
    public List<MealPrepBatchResponse> getActiveBatches(User currentUser) {
        return mealPrepBatchRepository
                .findByUserIdAndRemainingServingsGreaterThanOrderByCookedDateDesc(currentUser.getId(), 0.0)
                .stream()
                .map(batch -> mapToResponse(batch, scheduledMealRepository.findByBatchIdAndUserId(batch.getId(), currentUser.getId())))
                .collect(Collectors.toList());
    }

    /**
     * Retrieves all batches of the user, with the newest ones first.
     *
     * @param currentUser the currently authenticated user
     * @return a list of all batches
     */
    @Transactional(readOnly = true)
    public List<MealPrepBatchResponse> getAllBatches(User currentUser) {
        return mealPrepBatchRepository
                .findByUserIdOrderByCookedDateDesc(currentUser.getId())
                .stream()
                .map(batch -> mapToResponse(batch, scheduledMealRepository.findByBatchIdAndUserId(batch.getId(), currentUser.getId())))
                .collect(Collectors.toList());
    }

    /**
     * Adds a schedule entry with servings taken from an existing batch.
     * The entry becomes the day of cooking if it is the earliest one of the batch.
     *
     * @param batchId     the unique identifier of the batch
     * @param request     the date, meal type and number of servings
     * @param currentUser the currently authenticated user
     * @return the created schedule entry
     * @throws ResourceNotFoundException if the batch does not exist or belongs to another user
     * @throws IllegalArgumentException  if the batch does not have enough remaining servings
     */
    @Transactional
    public ScheduledMealResponse assignFromBatch(UUID batchId, MealPrepAssignRequest request, User currentUser) {
        MealPrepBatch batch = mealPrepBatchRepository.findByIdAndUserId(batchId, currentUser.getId())
                .orElseThrow(() -> new ResourceNotFoundException("Meal prep batch not found: " + batchId));

        if (request.getServings() > batch.getRemainingServings()) {
            throw new IllegalArgumentException("Not enough remaining servings in this batch.");
        }

        batch.setRemainingServings(round1(batch.getRemainingServings() - request.getServings()));
        mealPrepBatchRepository.save(batch);

        ScheduledMeal entry = new ScheduledMeal();
        entry.setUser(currentUser);
        entry.setMeal(batch.getMeal());
        entry.setBatch(batch);
        entry.setScheduledDate(request.getScheduledDate());
        entry.setScheduledTime(request.getScheduledTime());
        entry.setMealType(request.getMealType());
        entry.setServings(request.getServings());
        entry.setEaten(false);

        ScheduledMeal saved = scheduledMealRepository.save(entry);
        scheduledMealService.refreshPrepDay(batch, currentUser);
        return scheduledMealService.mapToResponse(saved);
    }

    /**
     * Deletes a batch. Its schedule entries are either deleted too or kept as regular planned meals.
     * When the entries are deleted, the products taken for them return to the pantry.
     *
     * @param batchId              the unique identifier of the batch to delete
     * @param deleteScheduledMeals whether to delete the linked schedule entries as well
     * @param currentUser          the currently authenticated user
     * @throws ResourceNotFoundException if the batch does not exist or belongs to another user
     */
    @Transactional
    public void deleteBatch(UUID batchId, boolean deleteScheduledMeals, User currentUser) {
        MealPrepBatch batch = mealPrepBatchRepository.findByIdAndUserId(batchId, currentUser.getId())
                .orElseThrow(() -> new ResourceNotFoundException("Meal prep batch not found: " + batchId));

        List<ScheduledMeal> linkedEntries = scheduledMealRepository.findByBatchIdAndUserId(batchId, currentUser.getId());
        if (deleteScheduledMeals) {
            linkedEntries.forEach(pantryConsumptionService::restore);
            scheduledMealRepository.deleteAll(linkedEntries);
        } else {
            for (ScheduledMeal entry : linkedEntries) {
                entry.setBatch(null);
            }
            scheduledMealRepository.saveAll(linkedEntries);
        }

        mealPrepBatchRepository.delete(batch);
    }

    /** Converts a batch and its schedule entries to the response DTO, with nutritional values per serving. */
    private MealPrepBatchResponse mapToResponse(MealPrepBatch batch, List<ScheduledMeal> entries) {
        Meal meal = batch.getMeal();
        int defaultServings = Math.max(1, meal.getDefaultServings());

        double calories = 0;
        double protein = 0;
        double fats = 0;
        double carbs = 0;

        if (meal.getIngredients() != null) {
            for (MealIngredient mi : meal.getIngredients()) {
                Ingredient ing = mi.getIngredient();
                if (ing == null) {
                    continue;
                }
                double factor = (mi.getWeightG() / 100.0) / defaultServings;
                calories += safe(ing.getCalories100g()) * factor;
                protein += safe(ing.getProtein100g()) * factor;
                fats += safe(ing.getFats100g()) * factor;
                carbs += safe(ing.getCarbs100g()) * factor;
            }
        }

        List<ScheduledMealResponse> mappedEntries = entries.stream()
                .map(scheduledMealService::mapToResponse)
                .collect(Collectors.toList());

        double othersServings = entries.stream()
                .mapToDouble(ScheduledMeal::getOthersServings)
                .sum();

        return MealPrepBatchResponse.builder()
                .id(batch.getId())
                .mealId(meal.getId())
                .mealName(meal.getName())
                .mealNameEn(meal.getNameEn())
                .cookedDate(batch.getCookedDate())
                .totalServings(batch.getTotalServings())
                .remainingServings(batch.getRemainingServings())
                .othersServings(round1(othersServings))
                .caloriesPerServing(Math.round(calories))
                .proteinPerServing(round1(protein))
                .fatsPerServing(round1(fats))
                .carbsPerServing(round1(carbs))
                .scheduledMeals(mappedEntries)
                .build();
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
