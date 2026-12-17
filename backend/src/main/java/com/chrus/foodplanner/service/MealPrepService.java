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
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import java.util.stream.Collectors;

@Service
@RequiredArgsConstructor
public class MealPrepService {

    private final MealPrepBatchRepository mealPrepBatchRepository;
    private final ScheduledMealRepository scheduledMealRepository;
    private final MealRepository mealRepository;
    private final ScheduledMealService scheduledMealService;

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

        // Servings for other people are taken from the batch just like the user's own servings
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
        for (int i = 0; i < slots.size(); i++) {
            MealPrepRequest.BatchScheduleSlot slot = slots.get(i);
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
            entry.setPrepDay(i == 0);
            createdEntries.add(entry);
        }

        List<ScheduledMeal> savedEntries = scheduledMealRepository.saveAll(createdEntries);
        return mapToResponse(savedBatch, savedEntries);
    }

    @Transactional(readOnly = true)
    public List<MealPrepBatchResponse> getActiveBatches(User currentUser) {
        return mealPrepBatchRepository
                .findByUserIdAndRemainingServingsGreaterThanOrderByCookedDateDesc(currentUser.getId(), 0.0)
                .stream()
                .map(batch -> mapToResponse(batch, scheduledMealRepository.findByBatchIdAndUserId(batch.getId(), currentUser.getId())))
                .collect(Collectors.toList());
    }

    @Transactional(readOnly = true)
    public List<MealPrepBatchResponse> getAllBatches(User currentUser) {
        return mealPrepBatchRepository
                .findByUserIdOrderByCookedDateDesc(currentUser.getId())
                .stream()
                .map(batch -> mapToResponse(batch, scheduledMealRepository.findByBatchIdAndUserId(batch.getId(), currentUser.getId())))
                .collect(Collectors.toList());
    }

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
        entry.setPrepDay(false);

        ScheduledMeal saved = scheduledMealRepository.save(entry);
        return scheduledMealService.mapToResponse(saved);
    }

    @Transactional
    public void deleteBatch(UUID batchId, boolean deleteScheduledMeals, User currentUser) {
        MealPrepBatch batch = mealPrepBatchRepository.findByIdAndUserId(batchId, currentUser.getId())
                .orElseThrow(() -> new ResourceNotFoundException("Meal prep batch not found: " + batchId));

        List<ScheduledMeal> linkedEntries = scheduledMealRepository.findByBatchIdAndUserId(batchId, currentUser.getId());
        if (deleteScheduledMeals) {
            scheduledMealRepository.deleteAll(linkedEntries);
        } else {
            for (ScheduledMeal entry : linkedEntries) {
                entry.setBatch(null);
            }
            scheduledMealRepository.saveAll(linkedEntries);
        }

        mealPrepBatchRepository.delete(batch);
    }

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

    private double safe(Double value) {
        return value != null ? value : 0.0;
    }

    private double round1(double value) {
        return Math.round(value * 10.0) / 10.0;
    }
}
