package com.chrus.foodplanner.service;

import com.chrus.foodplanner.dto.MealPrepAssignRequest;
import com.chrus.foodplanner.dto.MealPrepBatchResponse;
import com.chrus.foodplanner.dto.MealPrepRequest;
import com.chrus.foodplanner.dto.ScheduledMealResponse;
import com.chrus.foodplanner.exception.ResourceNotFoundException;
import com.chrus.foodplanner.model.*;
import com.chrus.foodplanner.model.enums.MealTypeEnum;
import com.chrus.foodplanner.repository.MealPrepBatchRepository;
import com.chrus.foodplanner.repository.MealRepository;
import com.chrus.foodplanner.repository.ScheduledMealRepository;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.time.LocalDate;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyList;
import static org.mockito.Mockito.*;

/**
 * Unit tests for {@link MealPrepService}, verifying batch creation, serving deduction,
 * schedule slot assignment, and batch deletion with or without linked scheduled meals.
 */
@ExtendWith(MockitoExtension.class)
class MealPrepServiceTest {

    @Mock
    private MealPrepBatchRepository mealPrepBatchRepository;

    @Mock
    private ScheduledMealRepository scheduledMealRepository;

    @Mock
    private MealRepository mealRepository;

    @Mock
    private ScheduledMealService scheduledMealService;

    @Mock
    private PantryConsumptionService pantryConsumptionService;

    @InjectMocks
    private MealPrepService mealPrepService;

    /**
     * Verifies that creating a batch calculates remaining servings, marks only the first
     * scheduled slot as prepDay, and computes per-serving macros.
     */
    @Test
    void shouldCreateBatchAndScheduleSlotsWithFirstMarkedAsPrepDay() {
        User user = createUser();
        Meal meal = createMealWithMacros();

        MealPrepRequest.BatchScheduleSlot slot1 = new MealPrepRequest.BatchScheduleSlot();
        slot1.setScheduledDate(LocalDate.of(2026, 12, 2));
        slot1.setMealType(MealTypeEnum.LUNCH);
        slot1.setServings(1.5);

        MealPrepRequest.BatchScheduleSlot slot2 = new MealPrepRequest.BatchScheduleSlot();
        slot2.setScheduledDate(LocalDate.of(2026, 12, 3));
        slot2.setMealType(MealTypeEnum.LUNCH);
        slot2.setServings(1.0);

        MealPrepRequest request = new MealPrepRequest();
        request.setMealId(meal.getId());
        request.setCookedDate(LocalDate.of(2026, 12, 2));
        request.setTotalServings(4.0);
        request.setScheduleSlots(List.of(slot1, slot2));

        when(mealRepository.findAllAvailableForUser(user)).thenReturn(List.of(meal));
        when(mealPrepBatchRepository.save(any(MealPrepBatch.class))).thenAnswer(invocation -> {
            MealPrepBatch batch = invocation.getArgument(0);
            batch.setId(UUID.randomUUID());
            return batch;
        });
        when(scheduledMealRepository.saveAll(anyList())).thenAnswer(invocation -> invocation.getArgument(0));
        when(scheduledMealService.mapToResponse(any(ScheduledMeal.class)))
                .thenReturn(ScheduledMealResponse.builder().build());

        MealPrepBatchResponse response = mealPrepService.createBatch(request, user);

        assertThat(response.getTotalServings()).isEqualTo(4.0);
        assertThat(response.getRemainingServings()).isEqualTo(1.5);
        assertThat(response.getCaloriesPerServing()).isEqualTo(200L);
        assertThat(response.getScheduledMeals()).hasSize(2);

        @SuppressWarnings("unchecked")
        ArgumentCaptor<List<ScheduledMeal>> entriesCaptor = ArgumentCaptor.forClass(List.class);
        verify(scheduledMealRepository).saveAll(entriesCaptor.capture());

        List<ScheduledMeal> savedEntries = entriesCaptor.getValue();
        assertThat(savedEntries.get(0).isPrepDay()).isTrue();
        assertThat(savedEntries.get(1).isPrepDay()).isFalse();
    }

    /**
     * Verifies that creating a batch for a meal not accessible to the user throws {@link ResourceNotFoundException}.
     */
    @Test
    void shouldThrowResourceNotFoundException_whenMealNotAvailableForBatch() {
        User user = createUser();
        UUID missingMealId = UUID.randomUUID();

        MealPrepRequest request = new MealPrepRequest();
        request.setMealId(missingMealId);
        request.setTotalServings(3.0);

        when(mealRepository.findAllAvailableForUser(user)).thenReturn(List.of());

        assertThatThrownBy(() -> mealPrepService.createBatch(request, user))
                .isInstanceOf(ResourceNotFoundException.class)
                .hasMessage("Meal not found: " + missingMealId);

        verifyNoInteractions(mealPrepBatchRepository);
    }

    /**
     * Verifies that assigning more servings than totalServings during batch creation throws {@link IllegalArgumentException}.
     */
    @Test
    void shouldThrowIllegalArgumentException_whenAssignedServingsExceedTotal() {
        User user = createUser();
        Meal meal = createMealWithMacros();

        MealPrepRequest.BatchScheduleSlot slot = new MealPrepRequest.BatchScheduleSlot();
        slot.setServings(5.0);

        MealPrepRequest request = new MealPrepRequest();
        request.setMealId(meal.getId());
        request.setTotalServings(4.0);
        request.setScheduleSlots(List.of(slot));

        when(mealRepository.findAllAvailableForUser(user)).thenReturn(List.of(meal));

        assertThatThrownBy(() -> mealPrepService.createBatch(request, user))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessage("Assigned servings exceed total cooked servings.");

        verify(mealPrepBatchRepository, never()).save(any());
    }

    /**
     * Verifies that servings for other people are stored on the scheduled meal and taken from the batch,
     * while the user's own servings stay separate.
     */
    @Test
    void shouldStoreOthersServingsAndDeductThemFromBatch() {
        User user = createUser();
        Meal meal = createMealWithMacros();

        MealPrepRequest.BatchScheduleSlot familyDinner = new MealPrepRequest.BatchScheduleSlot();
        familyDinner.setScheduledDate(LocalDate.of(2026, 12, 18));
        familyDinner.setMealType(MealTypeEnum.LUNCH);
        familyDinner.setServings(1.0);
        familyDinner.setOthersServings(3.0);

        MealPrepRequest.BatchScheduleSlot leftovers = new MealPrepRequest.BatchScheduleSlot();
        leftovers.setScheduledDate(LocalDate.of(2026, 12, 19));
        leftovers.setMealType(MealTypeEnum.LUNCH);
        leftovers.setServings(1.0);

        MealPrepRequest request = new MealPrepRequest();
        request.setMealId(meal.getId());
        request.setCookedDate(LocalDate.of(2026, 12, 18));
        request.setTotalServings(6.0);
        request.setScheduleSlots(List.of(familyDinner, leftovers));

        when(mealRepository.findAllAvailableForUser(user)).thenReturn(List.of(meal));
        when(mealPrepBatchRepository.save(any(MealPrepBatch.class))).thenAnswer(invocation -> {
            MealPrepBatch batch = invocation.getArgument(0);
            batch.setId(UUID.randomUUID());
            return batch;
        });
        when(scheduledMealRepository.saveAll(anyList())).thenAnswer(invocation -> invocation.getArgument(0));
        when(scheduledMealService.mapToResponse(any(ScheduledMeal.class)))
                .thenReturn(ScheduledMealResponse.builder().build());

        MealPrepBatchResponse response = mealPrepService.createBatch(request, user);

        assertThat(response.getRemainingServings()).isEqualTo(1.0);
        assertThat(response.getOthersServings()).isEqualTo(3.0);

        @SuppressWarnings("unchecked")
        ArgumentCaptor<List<ScheduledMeal>> entriesCaptor = ArgumentCaptor.forClass(List.class);
        verify(scheduledMealRepository).saveAll(entriesCaptor.capture());

        List<ScheduledMeal> savedEntries = entriesCaptor.getValue();
        assertThat(savedEntries.get(0).getServings()).isEqualTo(1.0);
        assertThat(savedEntries.get(0).getOthersServings()).isEqualTo(3.0);
        assertThat(savedEntries.get(1).getOthersServings()).isEqualTo(0.0);
    }

    /**
     * Verifies that servings for other people count towards the batch total.
     */
    @Test
    void shouldThrowIllegalArgumentException_whenOwnAndOthersServingsExceedTotal() {
        User user = createUser();
        Meal meal = createMealWithMacros();

        MealPrepRequest.BatchScheduleSlot slot = new MealPrepRequest.BatchScheduleSlot();
        slot.setServings(1.0);
        slot.setOthersServings(4.0);

        MealPrepRequest request = new MealPrepRequest();
        request.setMealId(meal.getId());
        request.setTotalServings(4.0);
        request.setScheduleSlots(List.of(slot));

        when(mealRepository.findAllAvailableForUser(user)).thenReturn(List.of(meal));

        assertThatThrownBy(() -> mealPrepService.createBatch(request, user))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessage("Assigned servings exceed total cooked servings.");

        verify(mealPrepBatchRepository, never()).save(any());
    }

    /**
     * Verifies that a scheduled meal without any servings is rejected.
     */
    @Test
    void shouldThrowIllegalArgumentException_whenSlotHasNoServings() {
        User user = createUser();
        Meal meal = createMealWithMacros();

        MealPrepRequest.BatchScheduleSlot slot = new MealPrepRequest.BatchScheduleSlot();
        slot.setServings(0.0);

        MealPrepRequest request = new MealPrepRequest();
        request.setMealId(meal.getId());
        request.setTotalServings(4.0);
        request.setScheduleSlots(List.of(slot));

        when(mealRepository.findAllAvailableForUser(user)).thenReturn(List.of(meal));

        assertThatThrownBy(() -> mealPrepService.createBatch(request, user))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessage("Each scheduled meal needs at least one serving.");

        verify(mealPrepBatchRepository, never()).save(any());
    }

    /**
     * Verifies that assigning servings from an existing batch deducts remainingServings and creates a scheduled meal.
     */
    @Test
    void shouldAssignServingsFromBatchAndDecrementRemaining() {
        User user = createUser();
        Meal meal = createMealWithMacros();

        MealPrepBatch batch = new MealPrepBatch();
        batch.setId(UUID.randomUUID());
        batch.setUser(user);
        batch.setMeal(meal);
        batch.setTotalServings(4.0);
        batch.setRemainingServings(2.5);

        MealPrepAssignRequest request = new MealPrepAssignRequest();
        request.setScheduledDate(LocalDate.of(2026, 12, 4));
        request.setMealType(MealTypeEnum.DINNER);
        request.setServings(1.5);

        ScheduledMealResponse expectedResponse = ScheduledMealResponse.builder().name("Curry").build();

        when(mealPrepBatchRepository.findByIdAndUserId(batch.getId(), user.getId())).thenReturn(Optional.of(batch));
        when(scheduledMealRepository.save(any(ScheduledMeal.class))).thenAnswer(invocation -> invocation.getArgument(0));
        when(scheduledMealService.mapToResponse(any(ScheduledMeal.class))).thenReturn(expectedResponse);

        ScheduledMealResponse response = mealPrepService.assignFromBatch(batch.getId(), request, user);

        assertThat(batch.getRemainingServings()).isEqualTo(1.0);
        assertThat(response).isSameAs(expectedResponse);
        verify(mealPrepBatchRepository).save(batch);
        verify(scheduledMealRepository).save(any(ScheduledMeal.class));
    }

    /**
     * Verifies that requesting more servings than remain in the batch throws {@link IllegalArgumentException}.
     */
    @Test
    void shouldThrowIllegalArgumentException_whenNotEnoughRemainingServings() {
        User user = createUser();
        MealPrepBatch batch = new MealPrepBatch();
        batch.setId(UUID.randomUUID());
        batch.setRemainingServings(1.0);

        MealPrepAssignRequest request = new MealPrepAssignRequest();
        request.setServings(2.0);

        when(mealPrepBatchRepository.findByIdAndUserId(batch.getId(), user.getId())).thenReturn(Optional.of(batch));

        assertThatThrownBy(() -> mealPrepService.assignFromBatch(batch.getId(), request, user))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessage("Not enough remaining servings in this batch.");

        verify(scheduledMealRepository, never()).save(any());
    }

    /**
     * Verifies that deleting a batch with deleteScheduledMeals=true removes both linked entries and the batch,
     * and returns the products taken for the entries to the pantry.
     */
    @Test
    void shouldDeleteLinkedMealsAndBatch_whenDeleteScheduledMealsIsTrue() {
        User user = createUser();
        MealPrepBatch batch = new MealPrepBatch();
        batch.setId(UUID.randomUUID());

        ScheduledMeal entry = new ScheduledMeal();
        entry.setBatch(batch);

        when(mealPrepBatchRepository.findByIdAndUserId(batch.getId(), user.getId())).thenReturn(Optional.of(batch));
        when(scheduledMealRepository.findByBatchIdAndUserId(batch.getId(), user.getId())).thenReturn(List.of(entry));

        mealPrepService.deleteBatch(batch.getId(), true, user);

        verify(pantryConsumptionService).restore(entry);
        verify(scheduledMealRepository).deleteAll(List.of(entry));
        verify(mealPrepBatchRepository).delete(batch);
    }

    /**
     * Verifies that deleting a batch with deleteScheduledMeals=false unlinks scheduled meals instead of deleting them.
     */
    @Test
    void shouldUnlinkScheduledMealsAndDeleteBatch_whenDeleteScheduledMealsIsFalse() {
        User user = createUser();
        MealPrepBatch batch = new MealPrepBatch();
        batch.setId(UUID.randomUUID());

        ScheduledMeal entry = new ScheduledMeal();
        entry.setBatch(batch);

        when(mealPrepBatchRepository.findByIdAndUserId(batch.getId(), user.getId())).thenReturn(Optional.of(batch));
        when(scheduledMealRepository.findByBatchIdAndUserId(batch.getId(), user.getId())).thenReturn(List.of(entry));

        mealPrepService.deleteBatch(batch.getId(), false, user);

        assertThat(entry.getBatch()).isNull();
        verify(scheduledMealRepository).saveAll(List.of(entry));
        verify(scheduledMealRepository, never()).deleteAll(anyList());
        verify(mealPrepBatchRepository).delete(batch);
    }

    private User createUser() {
        User user = new User();
        user.setId(UUID.randomUUID());
        return user;
    }

    private Meal createMealWithMacros() {
        Ingredient rice = new Ingredient();
        rice.setId(UUID.randomUUID());
        rice.setName("Rice");
        rice.setCalories100g(200.0);
        rice.setProtein100g(10.0);
        rice.setFats100g(4.0);
        rice.setCarbs100g(30.0);

        Meal meal = new Meal();
        meal.setId(UUID.randomUUID());
        meal.setName("Curry");
        meal.setDefaultServings(2);

        MealIngredient mi = new MealIngredient();
        mi.setMeal(meal);
        mi.setIngredient(rice);
        mi.setWeightG(200.0);
        meal.setIngredients(List.of(mi));
        return meal;
    }
}
