package com.chrus.foodplanner.service;

import com.chrus.foodplanner.dto.ScheduledMealIngredientRequest;
import com.chrus.foodplanner.dto.ScheduledMealIngredientsResponse;
import com.chrus.foodplanner.dto.ScheduledMealRequest;
import com.chrus.foodplanner.dto.ScheduledMealResponse;
import com.chrus.foodplanner.dto.ScheduledMealUpdateRequest;
import com.chrus.foodplanner.exception.ResourceNotFoundException;
import com.chrus.foodplanner.model.*;
import com.chrus.foodplanner.model.enums.MealTypeEnum;
import com.chrus.foodplanner.repository.IngredientRepository;
import com.chrus.foodplanner.repository.MealPrepBatchRepository;
import com.chrus.foodplanner.repository.MealRepository;
import com.chrus.foodplanner.repository.ScheduledMealRepository;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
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
import static org.mockito.Mockito.*;

/**
 * Unit tests for {@link ScheduledMealService}, verifying schedule creation,
 * macro calculations for meals and standalone ingredients, and meal-prep batch
 * serving restoration and deduction during updates and deletions.
 */
@ExtendWith(MockitoExtension.class)
class ScheduledMealServiceTest {

    @Mock
    private ScheduledMealRepository scheduledMealRepository;

    @Mock
    private MealRepository mealRepository;

    @Mock
    private IngredientRepository ingredientRepository;

    @Mock
    private MealPrepBatchRepository mealPrepBatchRepository;

    @Mock
    private PantryConsumptionService pantryConsumptionService;

    @InjectMocks
    private ScheduledMealService scheduledMealService;

    /**
     * Verifies that scheduling a recipe scales its calories and macronutrients
     * based on planned servings and defaultServings.
     */
    @Test
    void shouldCreateScheduledMealFromRecipeAndCalculateMacros() {
        User user = createUser();
        Meal meal = createMealWithRice(2, 200.0);

        ScheduledMealRequest request = new ScheduledMealRequest();
        request.setMealId(meal.getId());
        request.setScheduledDate(LocalDate.of(2026, 12, 2));
        request.setMealType(MealTypeEnum.LUNCH);
        request.setServings(1.5);

        when(mealRepository.findById(meal.getId())).thenReturn(Optional.of(meal));
        when(scheduledMealRepository.save(any(ScheduledMeal.class))).thenAnswer(invocation -> {
            ScheduledMeal saved = invocation.getArgument(0);
            saved.setId(UUID.randomUUID());
            return saved;
        });

        ScheduledMealResponse response = scheduledMealService.createScheduledMeal(request, user);

        assertThat(response.getName()).isEqualTo("Rice Bowl");
        assertThat(response.getUnit()).isEqualTo("portion");
        assertThat(response.getCalories()).isEqualTo(450L);
        assertThat(response.getProtein()).isEqualTo(15.0);
        assertThat(response.getFats()).isEqualTo(3.0);
        assertThat(response.getCarbs()).isEqualTo(90.0);
    }

    /**
     * Verifies that scheduling a standalone ingredient calculates macros per 100g
     * and sets the unit to grams.
     */
    @Test
    void shouldCreateScheduledMealFromStandaloneIngredient() {
        User user = createUser();
        Ingredient banana = createIngredient("Banana", 100.0, 2.0, 0.5, 22.0);

        ScheduledMealRequest request = new ScheduledMealRequest();
        request.setIngredientId(banana.getId());
        request.setScheduledDate(LocalDate.of(2026, 12, 2));
        request.setMealType(MealTypeEnum.SNACK);
        request.setServings(150.0);

        when(ingredientRepository.findById(banana.getId())).thenReturn(Optional.of(banana));
        when(scheduledMealRepository.save(any(ScheduledMeal.class))).thenAnswer(invocation -> invocation.getArgument(0));

        ScheduledMealResponse response = scheduledMealService.createScheduledMeal(request, user);

        assertThat(response.getName()).isEqualTo("Banana");
        assertThat(response.getUnit()).isEqualTo("g");
        assertThat(response.getCalories()).isEqualTo(150L);
        assertThat(response.getCarbs()).isEqualTo(33.0);
    }

    /**
     * Verifies that an entry added in the diary is stored as already moved to the diary.
     */
    @Test
    void shouldStoreDiaryEntryAsEaten_whenAddedInDiary() {
        User user = createUser();
        Ingredient banana = createIngredient("Banana", 100.0, 2.0, 0.5, 22.0);

        ScheduledMealRequest request = new ScheduledMealRequest();
        request.setIngredientId(banana.getId());
        request.setScheduledDate(LocalDate.of(2026, 12, 2));
        request.setMealType(MealTypeEnum.SNACK);
        request.setServings(100.0);
        request.setAddedInDiary(true);

        when(ingredientRepository.findById(banana.getId())).thenReturn(Optional.of(banana));
        when(scheduledMealRepository.save(any(ScheduledMeal.class))).thenAnswer(invocation -> invocation.getArgument(0));

        ScheduledMealResponse response = scheduledMealService.createScheduledMeal(request, user);

        assertThat(response.isAddedInDiary()).isTrue();
        assertThat(response.isEaten()).isTrue();
    }

    /**
     * Verifies that an entry added in the diary cannot be moved back to the calendar.
     */
    @Test
    void shouldThrowIllegalArgumentException_whenMovingDiaryOnlyEntryBackToCalendar() {
        User user = createUser();
        ScheduledMeal entry = new ScheduledMeal();
        entry.setId(UUID.randomUUID());
        entry.setUser(user);
        entry.setEaten(true);
        entry.setAddedInDiary(true);

        ScheduledMealUpdateRequest request = new ScheduledMealUpdateRequest();
        request.setIsEaten(false);

        when(scheduledMealRepository.findByIdAndUserId(entry.getId(), user.getId())).thenReturn(Optional.of(entry));

        assertThatThrownBy(() -> scheduledMealService.updateScheduledMeal(entry.getId(), request, user))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessage("An entry added in the diary cannot be moved back to the calendar.");
    }

    /**
     * Verifies that providing both mealId and ingredientId throws {@link IllegalArgumentException}.
     */
    @Test
    void shouldThrowIllegalArgumentException_whenBothMealAndIngredientProvided() {
        User user = createUser();
        ScheduledMealRequest request = new ScheduledMealRequest();
        request.setMealId(UUID.randomUUID());
        request.setIngredientId(UUID.randomUUID());

        assertThatThrownBy(() -> scheduledMealService.createScheduledMeal(request, user))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessage("Provide either mealId or ingredientId, not both.");

        verifyNoInteractions(scheduledMealRepository);
    }

    /**
     * Verifies that creating a scheduled meal with a non-existent mealId throws {@link ResourceNotFoundException}.
     */
    @Test
    void shouldThrowResourceNotFoundException_whenMealDoesNotExist() {
        User user = createUser();
        UUID missingId = UUID.randomUUID();

        ScheduledMealRequest request = new ScheduledMealRequest();
        request.setMealId(missingId);

        when(mealRepository.findById(missingId)).thenReturn(Optional.empty());

        assertThatThrownBy(() -> scheduledMealService.createScheduledMeal(request, user))
                .isInstanceOf(ResourceNotFoundException.class)
                .hasMessage("Meal not found: " + missingId);
    }

    /**
     * Verifies that increasing servings on a batch-linked scheduled meal deducts the difference
     * from the batch's remainingServings.
     */
    @Test
    void shouldDeductRemainingBatchServings_whenUpdatingServingsUpwards() {
        User user = createUser();
        Meal meal = createMealWithRice(1, 100.0);

        MealPrepBatch batch = new MealPrepBatch();
        batch.setId(UUID.randomUUID());
        batch.setTotalServings(4.0);
        batch.setRemainingServings(2.0);

        ScheduledMeal entry = new ScheduledMeal();
        entry.setId(UUID.randomUUID());
        entry.setUser(user);
        entry.setMeal(meal);
        entry.setBatch(batch);
        entry.setServings(1.0);

        ScheduledMealUpdateRequest request = new ScheduledMealUpdateRequest();
        request.setServings(2.5);
        request.setIsEaten(true);

        when(scheduledMealRepository.findByIdAndUserId(entry.getId(), user.getId()))
                .thenReturn(Optional.of(entry));
        when(scheduledMealRepository.save(entry)).thenReturn(entry);

        ScheduledMealResponse response = scheduledMealService.updateScheduledMeal(entry.getId(), request, user);

        assertThat(batch.getRemainingServings()).isEqualTo(0.5);
        assertThat(response.getServings()).isEqualTo(2.5);
        assertThat(response.isEaten()).isTrue();
        verify(mealPrepBatchRepository).save(batch);
    }

    /**
     * Verifies that clearScheduledTime removes the time, while a null scheduledTime alone keeps it.
     */
    @Test
    void shouldClearScheduledTime_onlyWhenExplicitlyRequested() {
        User user = createUser();
        Meal meal = createMealWithRice(1, 100.0);

        ScheduledMeal entry = new ScheduledMeal();
        entry.setId(UUID.randomUUID());
        entry.setUser(user);
        entry.setMeal(meal);
        entry.setServings(1.0);
        entry.setScheduledTime(java.time.LocalTime.of(8, 30));

        when(scheduledMealRepository.findByIdAndUserId(entry.getId(), user.getId()))
                .thenReturn(Optional.of(entry));
        when(scheduledMealRepository.save(entry)).thenReturn(entry);

        ScheduledMealUpdateRequest keepRequest = new ScheduledMealUpdateRequest();
        keepRequest.setServings(1.5);
        scheduledMealService.updateScheduledMeal(entry.getId(), keepRequest, user);
        assertThat(entry.getScheduledTime()).isEqualTo(java.time.LocalTime.of(8, 30));

        ScheduledMealUpdateRequest clearRequest = new ScheduledMealUpdateRequest();
        clearRequest.setClearScheduledTime(true);
        ScheduledMealResponse response = scheduledMealService.updateScheduledMeal(entry.getId(), clearRequest, user);
        assertThat(entry.getScheduledTime()).isNull();
        assertThat(response.getScheduledTime()).isNull();
    }

    /**
     * Verifies that requesting more servings than available in the linked batch throws {@link IllegalArgumentException}.
     */
    @Test
    void shouldThrowIllegalArgumentException_whenUpdateExceedsRemainingBatchServings() {
        User user = createUser();
        MealPrepBatch batch = new MealPrepBatch();
        batch.setTotalServings(4.0);
        batch.setRemainingServings(0.5);

        ScheduledMeal entry = new ScheduledMeal();
        entry.setId(UUID.randomUUID());
        entry.setUser(user);
        entry.setBatch(batch);
        entry.setServings(1.0);

        ScheduledMealUpdateRequest request = new ScheduledMealUpdateRequest();
        request.setServings(2.0);

        when(scheduledMealRepository.findByIdAndUserId(entry.getId(), user.getId()))
                .thenReturn(Optional.of(entry));

        assertThatThrownBy(() -> scheduledMealService.updateScheduledMeal(entry.getId(), request, user))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessage("Not enough remaining servings in this batch.");

        verify(scheduledMealRepository, never()).save(any());
    }

    /**
     * Verifies that deleting a batch-linked scheduled meal restores its servings back to the batch.
     */
    @Test
    void shouldRestoreBatchServings_whenDeletingBatchLinkedScheduledMeal() {
        User user = createUser();
        MealPrepBatch batch = new MealPrepBatch();
        batch.setId(UUID.randomUUID());
        batch.setTotalServings(4.0);
        batch.setRemainingServings(1.0);

        ScheduledMeal entry = new ScheduledMeal();
        entry.setId(UUID.randomUUID());
        entry.setUser(user);
        entry.setBatch(batch);
        entry.setServings(1.5);

        when(scheduledMealRepository.findByIdAndUserId(entry.getId(), user.getId()))
                .thenReturn(Optional.of(entry));

        scheduledMealService.deleteScheduledMeal(entry.getId(), user);

        assertThat(batch.getRemainingServings()).isEqualTo(2.5);
        verify(mealPrepBatchRepository).save(batch);
        verify(scheduledMealRepository).delete(entry);
    }

    /**
     * Verifies that deleting a batch-linked scheduled meal also restores the servings planned for other people.
     */
    @Test
    void shouldRestoreOthersServings_whenDeletingBatchLinkedScheduledMeal() {
        User user = createUser();
        MealPrepBatch batch = new MealPrepBatch();
        batch.setId(UUID.randomUUID());
        batch.setTotalServings(6.0);
        batch.setRemainingServings(0.0);

        ScheduledMeal entry = new ScheduledMeal();
        entry.setId(UUID.randomUUID());
        entry.setUser(user);
        entry.setBatch(batch);
        entry.setServings(1.0);
        entry.setOthersServings(3.0);

        when(scheduledMealRepository.findByIdAndUserId(entry.getId(), user.getId()))
                .thenReturn(Optional.of(entry));

        scheduledMealService.deleteScheduledMeal(entry.getId(), user);

        assertThat(batch.getRemainingServings()).isEqualTo(4.0);
        verify(mealPrepBatchRepository).save(batch);
        verify(scheduledMealRepository).delete(entry);
    }

    /**
     * Verifies that deleting a non-existent scheduled meal throws {@link ResourceNotFoundException}.
     */
    @Test
    void shouldThrowResourceNotFoundException_whenDeletingMissingScheduledMeal() {
        User user = createUser();
        UUID missingId = UUID.randomUUID();

        when(scheduledMealRepository.findByIdAndUserId(missingId, user.getId()))
                .thenReturn(Optional.empty());

        assertThatThrownBy(() -> scheduledMealService.deleteScheduledMeal(missingId, user))
                .isInstanceOf(ResourceNotFoundException.class)
                .hasMessage("Scheduled meal not found: " + missingId);

        verify(scheduledMealRepository, never()).delete(any());
    }

    /**
     * Verifies that another user's private meal cannot be scheduled, even when its ID is known.
     */
    @Test
    void shouldThrowResourceNotFoundException_whenSchedulingAnotherUsersPrivateMeal() {
        User user = createUser();
        User owner = createUser();
        Meal privateMeal = createMealWithRice(1, 100.0);
        privateMeal.setPublic(false);
        privateMeal.setUser(owner);

        ScheduledMealRequest request = new ScheduledMealRequest();
        request.setMealId(privateMeal.getId());
        request.setScheduledDate(LocalDate.of(2026, 12, 2));
        request.setMealType(MealTypeEnum.LUNCH);
        request.setServings(1.0);

        when(mealRepository.findById(privateMeal.getId())).thenReturn(Optional.of(privateMeal));

        assertThatThrownBy(() -> scheduledMealService.createScheduledMeal(request, user))
                .isInstanceOf(ResourceNotFoundException.class)
                .hasMessage("Meal not found: " + privateMeal.getId());

        verify(scheduledMealRepository, never()).save(any());
    }

    /**
     * Verifies that a scheduled entry cannot be switched to another user's private meal.
     */
    @Test
    void shouldThrowResourceNotFoundException_whenReplacingWithAnotherUsersPrivateMeal() {
        User user = createUser();
        User owner = createUser();
        Meal privateMeal = createMealWithRice(1, 100.0);
        privateMeal.setPublic(false);
        privateMeal.setUser(owner);

        ScheduledMeal entry = new ScheduledMeal();
        entry.setId(UUID.randomUUID());
        entry.setUser(user);
        entry.setMeal(createMealWithRice(1, 100.0));
        entry.setServings(1.0);

        ScheduledMealUpdateRequest request = new ScheduledMealUpdateRequest();
        request.setMealId(privateMeal.getId());

        when(scheduledMealRepository.findByIdAndUserId(entry.getId(), user.getId()))
                .thenReturn(Optional.of(entry));
        when(mealRepository.findById(privateMeal.getId())).thenReturn(Optional.of(privateMeal));

        assertThatThrownBy(() -> scheduledMealService.updateScheduledMeal(entry.getId(), request, user))
                .isInstanceOf(ResourceNotFoundException.class);

        verify(scheduledMealRepository, never()).save(any());
    }

    /**
     * Verifies that the owner can schedule their own private meal.
     */
    @Test
    void shouldScheduleOwnPrivateMeal() {
        User user = createUser();
        Meal privateMeal = createMealWithRice(1, 100.0);
        privateMeal.setPublic(false);
        privateMeal.setUser(user);

        ScheduledMealRequest request = new ScheduledMealRequest();
        request.setMealId(privateMeal.getId());
        request.setScheduledDate(LocalDate.of(2026, 12, 2));
        request.setMealType(MealTypeEnum.LUNCH);
        request.setServings(1.0);

        when(mealRepository.findById(privateMeal.getId())).thenReturn(Optional.of(privateMeal));
        when(scheduledMealRepository.save(any(ScheduledMeal.class))).thenAnswer(invocation -> invocation.getArgument(0));

        ScheduledMealResponse response = scheduledMealService.createScheduledMeal(request, user);

        assertThat(response.getMealId()).isEqualTo(privateMeal.getId());
    }

    /**
     * Verifies that moving a meal back out of the diary returns its ingredients to the pantry,
     * while moving it into the diary does not touch the pantry.
     */
    @Test
    void shouldRestorePantry_onlyWhenMealLeavesTheDiary() {
        User user = createUser();
        ScheduledMeal entry = new ScheduledMeal();
        entry.setId(UUID.randomUUID());
        entry.setUser(user);
        entry.setMeal(createMealWithRice(1, 100.0));
        entry.setScheduledDate(LocalDate.of(2026, 12, 2));
        entry.setMealType(MealTypeEnum.LUNCH);
        entry.setServings(1);

        when(scheduledMealRepository.findByIdAndUserId(entry.getId(), user.getId())).thenReturn(Optional.of(entry));
        when(scheduledMealRepository.save(any(ScheduledMeal.class))).thenAnswer(invocation -> invocation.getArgument(0));

        ScheduledMealUpdateRequest moveIn = new ScheduledMealUpdateRequest();
        moveIn.setIsEaten(true);
        scheduledMealService.updateScheduledMeal(entry.getId(), moveIn, user);
        verify(pantryConsumptionService, never()).restore(any());

        ScheduledMealUpdateRequest moveOut = new ScheduledMealUpdateRequest();
        moveOut.setIsEaten(false);
        ScheduledMealResponse response = scheduledMealService.updateScheduledMeal(entry.getId(), moveOut, user);

        assertThat(response.isEaten()).isFalse();
        verify(pantryConsumptionService).restore(entry);
    }

    /**
     * Verifies that deleting a diary entry returns its ingredients to the pantry before removal.
     */
    @Test
    void shouldRestorePantry_whenDeletingDiaryEntry() {
        User user = createUser();
        ScheduledMeal entry = new ScheduledMeal();
        entry.setId(UUID.randomUUID());
        entry.setUser(user);
        entry.setIngredient(createIngredient("Apple", 52.0, 0.3, 0.2, 14.0));
        entry.setServings(150);
        entry.setEaten(true);
        entry.setAddedInDiary(true);

        when(scheduledMealRepository.findByIdAndUserId(entry.getId(), user.getId())).thenReturn(Optional.of(entry));

        scheduledMealService.deleteScheduledMeal(entry.getId(), user);

        verify(pantryConsumptionService).restore(entry);
        verify(scheduledMealRepository).delete(entry);
    }

    /**
     * Verifies that ingredients changed for one entry are stored with that entry only
     * and that its calories and macros are calculated from them instead of the recipe.
     */
    @Test
    void shouldStoreChangedIngredientsAndRecalculateMacros() {
        User user = createUser();
        Meal meal = createMealWithRice(2, 200.0);
        Ingredient chicken = createIngredient("Chicken", 200.0, 30.0, 8.0, 0.0);
        ScheduledMeal entry = createEntry(user, meal, 1.5);

        ScheduledMealUpdateRequest request = new ScheduledMealUpdateRequest();
        request.setIngredients(List.of(
                ingredientRequest(meal.getIngredients().get(0).getIngredient().getId(), 50.0),
                ingredientRequest(chicken.getId(), 100.0)));

        when(scheduledMealRepository.findByIdAndUserId(entry.getId(), user.getId())).thenReturn(Optional.of(entry));
        when(ingredientRepository.findById(chicken.getId())).thenReturn(Optional.of(chicken));
        when(scheduledMealRepository.save(any(ScheduledMeal.class))).thenAnswer(invocation -> invocation.getArgument(0));

        ScheduledMealResponse response = scheduledMealService.updateScheduledMeal(entry.getId(), request, user);

        assertThat(entry.getCustomIngredients()).hasSize(2);
        assertThat(entry.getCustomIngredients().get(1).getIngredient()).isEqualTo(chicken);
        assertThat(entry.getCustomIngredients().get(1).getPosition()).isEqualTo(1);
        assertThat(meal.getIngredients().get(0).getWeightG()).isEqualTo(200.0);
        assertThat(response.isIngredientsChanged()).isTrue();
        // Rice 75 g (225 kcal) + chicken 150 g (300 kcal)
        assertThat(response.getCalories()).isEqualTo(525L);
        assertThat(response.getProtein()).isEqualTo(52.5);
    }

    /**
     * Verifies that sending the recipe's own amounts does not store a changed list.
     */
    @Test
    void shouldGoBackToRecipe_whenChangedIngredientsEqualRecipe() {
        User user = createUser();
        Meal meal = createMealWithRice(2, 200.0);
        Ingredient rice = meal.getIngredients().get(0).getIngredient();
        ScheduledMeal entry = createEntry(user, meal, 1.0);
        addCustomIngredient(entry, rice, 40.0);

        ScheduledMealUpdateRequest request = new ScheduledMealUpdateRequest();
        request.setIngredients(List.of(ingredientRequest(rice.getId(), 100.0)));

        when(scheduledMealRepository.findByIdAndUserId(entry.getId(), user.getId())).thenReturn(Optional.of(entry));
        when(scheduledMealRepository.save(any(ScheduledMeal.class))).thenAnswer(invocation -> invocation.getArgument(0));

        ScheduledMealResponse response = scheduledMealService.updateScheduledMeal(entry.getId(), request, user);

        assertThat(entry.getCustomIngredients()).isEmpty();
        assertThat(response.isIngredientsChanged()).isFalse();
        assertThat(response.getCalories()).isEqualTo(300L);
    }

    /**
     * Verifies that a meal can be scheduled with its ingredients already changed.
     */
    @Test
    void shouldCreateScheduledMealWithChangedIngredients() {
        User user = createUser();
        Meal meal = createMealWithRice(1, 100.0);
        Ingredient rice = meal.getIngredients().get(0).getIngredient();

        ScheduledMealRequest request = new ScheduledMealRequest();
        request.setMealId(meal.getId());
        request.setScheduledDate(LocalDate.of(2026, 12, 2));
        request.setMealType(MealTypeEnum.LUNCH);
        request.setServings(2.0);
        request.setIngredients(List.of(ingredientRequest(rice.getId(), 50.0)));

        when(mealRepository.findById(meal.getId())).thenReturn(Optional.of(meal));
        when(scheduledMealRepository.save(any(ScheduledMeal.class))).thenAnswer(invocation -> invocation.getArgument(0));

        ScheduledMealResponse response = scheduledMealService.createScheduledMeal(request, user);

        assertThat(response.isIngredientsChanged()).isTrue();
        // 2 servings of 50 g rice at 300 kcal / 100 g
        assertThat(response.getCalories()).isEqualTo(300L);
    }

    /**
     * Verifies that the reset flag brings the recipe back.
     */
    @Test
    void shouldClearChangedIngredients_whenResetRequested() {
        User user = createUser();
        Meal meal = createMealWithRice(1, 100.0);
        ScheduledMeal entry = createEntry(user, meal, 1.0);
        addCustomIngredient(entry, meal.getIngredients().get(0).getIngredient(), 10.0);

        ScheduledMealUpdateRequest request = new ScheduledMealUpdateRequest();
        request.setResetIngredients(true);

        when(scheduledMealRepository.findByIdAndUserId(entry.getId(), user.getId())).thenReturn(Optional.of(entry));
        when(scheduledMealRepository.save(any(ScheduledMeal.class))).thenAnswer(invocation -> invocation.getArgument(0));

        ScheduledMealResponse response = scheduledMealService.updateScheduledMeal(entry.getId(), request, user);

        assertThat(entry.getCustomIngredients()).isEmpty();
        assertThat(response.getCalories()).isEqualTo(300L);
    }

    /**
     * Verifies that replacing the meal of an entry drops the ingredients changed for the old meal.
     */
    @Test
    void shouldDropChangedIngredients_whenMealIsReplaced() {
        User user = createUser();
        Meal oldMeal = createMealWithRice(1, 100.0);
        Meal newMeal = createMealWithRice(1, 50.0);
        ScheduledMeal entry = createEntry(user, oldMeal, 1.0);
        addCustomIngredient(entry, oldMeal.getIngredients().get(0).getIngredient(), 10.0);

        ScheduledMealUpdateRequest request = new ScheduledMealUpdateRequest();
        request.setMealId(newMeal.getId());

        when(scheduledMealRepository.findByIdAndUserId(entry.getId(), user.getId())).thenReturn(Optional.of(entry));
        when(mealRepository.findById(newMeal.getId())).thenReturn(Optional.of(newMeal));
        when(scheduledMealRepository.save(any(ScheduledMeal.class))).thenAnswer(invocation -> invocation.getArgument(0));

        ScheduledMealResponse response = scheduledMealService.updateScheduledMeal(entry.getId(), request, user);

        assertThat(entry.getCustomIngredients()).isEmpty();
        assertThat(response.getCalories()).isEqualTo(150L);
    }

    /**
     * Verifies that a meal prep portion keeps the batch recipe.
     */
    @Test
    void shouldRejectChangedIngredients_forMealPrepPortion() {
        User user = createUser();
        Meal meal = createMealWithRice(1, 100.0);
        ScheduledMeal entry = createEntry(user, meal, 1.0);
        MealPrepBatch batch = new MealPrepBatch();
        batch.setId(UUID.randomUUID());
        entry.setBatch(batch);

        ScheduledMealUpdateRequest request = new ScheduledMealUpdateRequest();
        request.setIngredients(List.of(ingredientRequest(meal.getIngredients().get(0).getIngredient().getId(), 20.0)));

        when(scheduledMealRepository.findByIdAndUserId(entry.getId(), user.getId())).thenReturn(Optional.of(entry));

        assertThatThrownBy(() -> scheduledMealService.updateScheduledMeal(entry.getId(), request, user))
                .isInstanceOf(IllegalArgumentException.class);
        assertThat(entry.getCustomIngredients()).isEmpty();
    }

    /**
     * Verifies that the ingredient view returns both the entry's list and the recipe.
     */
    @Test
    void shouldReturnEntryIngredientsTogetherWithRecipe() {
        User user = createUser();
        Meal meal = createMealWithRice(2, 200.0);
        Ingredient rice = meal.getIngredients().get(0).getIngredient();
        ScheduledMeal entry = createEntry(user, meal, 1.0);
        addCustomIngredient(entry, rice, 60.0);

        when(scheduledMealRepository.findByIdAndUserId(entry.getId(), user.getId())).thenReturn(Optional.of(entry));

        ScheduledMealIngredientsResponse response = scheduledMealService.getIngredients(entry.getId(), user);

        assertThat(response.isIngredientsChanged()).isTrue();
        assertThat(response.isEditable()).isTrue();
        assertThat(response.getIngredients()).singleElement()
                .satisfies(i -> assertThat(i.getGramsPerServing()).isEqualTo(60.0));
        assertThat(response.getRecipe()).singleElement()
                .satisfies(i -> assertThat(i.getGramsPerServing()).isEqualTo(100.0));
    }

    private ScheduledMeal createEntry(User user, Meal meal, double servings) {
        ScheduledMeal entry = new ScheduledMeal();
        entry.setId(UUID.randomUUID());
        entry.setUser(user);
        entry.setMeal(meal);
        entry.setServings(servings);
        entry.setScheduledDate(LocalDate.of(2026, 12, 2));
        entry.setMealType(MealTypeEnum.LUNCH);
        return entry;
    }

    private void addCustomIngredient(ScheduledMeal entry, Ingredient ingredient, double gramsPerServing) {
        ScheduledMealIngredient smi = new ScheduledMealIngredient();
        smi.setScheduledMeal(entry);
        smi.setIngredient(ingredient);
        smi.setGramsPerServing(gramsPerServing);
        smi.setPosition(entry.getCustomIngredients().size());
        entry.getCustomIngredients().add(smi);
    }

    private ScheduledMealIngredientRequest ingredientRequest(UUID ingredientId, double gramsPerServing) {
        ScheduledMealIngredientRequest request = new ScheduledMealIngredientRequest();
        request.setIngredientId(ingredientId);
        request.setGramsPerServing(gramsPerServing);
        return request;
    }

    private User createUser() {
        User user = new User();
        user.setId(UUID.randomUUID());
        return user;
    }

    private Ingredient createIngredient(String name, double kcal, double protein, double fats, double carbs) {
        Ingredient ing = new Ingredient();
        ing.setId(UUID.randomUUID());
        ing.setName(name);
        ing.setCalories100g(kcal);
        ing.setProtein100g(protein);
        ing.setFats100g(fats);
        ing.setCarbs100g(carbs);
        return ing;
    }

    private Meal createMealWithRice(int defaultServings, double weightG) {
        Ingredient rice = createIngredient("Rice", 300.0, 10.0, 2.0, 60.0);

        Meal meal = new Meal();
        meal.setId(UUID.randomUUID());
        meal.setName("Rice Bowl");
        meal.setDefaultServings(defaultServings);
        meal.setPublic(true);

        MealIngredient mi = new MealIngredient();
        mi.setMeal(meal);
        mi.setIngredient(rice);
        mi.setWeightG(weightG);
        meal.setIngredients(List.of(mi));
        return meal;
    }
}
