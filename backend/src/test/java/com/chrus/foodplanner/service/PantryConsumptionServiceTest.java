package com.chrus.foodplanner.service;

import com.chrus.foodplanner.dto.PantryConsumeRequest;
import com.chrus.foodplanner.dto.PantryConsumeResponse;
import com.chrus.foodplanner.dto.PantryConsumptionPreviewRequest;
import com.chrus.foodplanner.dto.PantryConsumptionPreviewResponse;
import com.chrus.foodplanner.dto.PantryItemRequest;
import com.chrus.foodplanner.dto.ScheduledMealIngredientRequest;
import com.chrus.foodplanner.model.*;
import com.chrus.foodplanner.model.enums.MealTypeEnum;
import com.chrus.foodplanner.repository.*;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

/**
 * Unit tests for {@link PantryConsumptionService}, verifying the preview of pantry products used by meals,
 * deduction in order of expiration with unit conversion, meal prep batches, skipped ingredients,
 * protection against double deduction, and returning stock when a meal leaves the diary.
 */
@ExtendWith(MockitoExtension.class)
class PantryConsumptionServiceTest {

    @Mock
    private ScheduledMealRepository scheduledMealRepository;

    @Mock
    private MealRepository mealRepository;

    @Mock
    private IngredientRepository ingredientRepository;

    @Mock
    private PantryRepository pantryRepository;

    @Mock
    private PantryItemRepository pantryItemRepository;

    @Mock
    private PantryDeductionRepository pantryDeductionRepository;

    @Mock
    private PantryService pantryService;

    @InjectMocks
    private PantryConsumptionService pantryConsumptionService;

    private User user;
    private Pantry pantry;

    @BeforeEach
    void setUp() {
        user = new User();
        user.setId(UUID.randomUUID());
        pantry = new Pantry();
        pantry.setId(UUID.randomUUID());
        pantry.setUser(user);
    }

    /**
     * Verifies that the preview scales the recipe to the eaten portions, lists only products found
     * in the pantry, limits the amount to the stock, and reports the rest as missing.
     */
    @Test
    void shouldPreviewIngredientsFoundInPantry_andListMissingOnes() {
        Ingredient oats = createIngredient("Oats", null, null);
        Ingredient honey = createIngredient("Honey", null, null);
        Meal meal = createMeal(2, List.of(ingredientLine(oats, 120.0), ingredientLine(honey, 20.0)));
        ScheduledMeal entry = createEntry(meal, 1, true);

        PantryItem oatsRow = createPantryItem(oats, 50.0, "g", LocalDate.now().plusDays(2));

        stubEntry(entry);
        stubPantry(List.of(oatsRow));

        PantryConsumptionPreviewRequest request = new PantryConsumptionPreviewRequest();
        request.setScheduledMealIds(List.of(entry.getId()));

        PantryConsumptionPreviewResponse response = pantryConsumptionService.preview(request, user);

        assertThat(response.getGroups()).hasSize(1);
        PantryConsumptionPreviewResponse.Group group = response.getGroups().get(0);
        assertThat(group.getItems()).hasSize(1);
        PantryConsumptionPreviewResponse.Item item = group.getItems().get(0);
        assertThat(item.getName()).isEqualTo("Oats");
        assertThat(item.getRequiredGrams()).isEqualTo(60.0);
        assertThat(item.getDeductGrams()).isEqualTo(50.0);
        assertThat(item.isExpiringSoon()).isTrue();
        assertThat(group.getMissing()).extracting(PantryConsumptionPreviewResponse.Missing::getName)
                .containsExactly("Honey");
    }

    /**
     * Verifies that expired pantry rows are never offered for deduction.
     */
    @Test
    void shouldIgnoreExpiredPantryRows_inPreview() {
        Ingredient milk = createIngredient("Milk", null, null);
        Meal meal = createMeal(1, List.of(ingredientLine(milk, 200.0)));
        ScheduledMeal entry = createEntry(meal, 1, true);

        stubEntry(entry);
        stubPantry(List.of(createPantryItem(milk, 1000.0, "ml", LocalDate.now().minusDays(1))));

        PantryConsumptionPreviewRequest request = new PantryConsumptionPreviewRequest();
        request.setScheduledMealIds(List.of(entry.getId()));

        PantryConsumptionPreviewResponse.Group group = pantryConsumptionService.preview(request, user).getGroups().get(0);

        assertThat(group.getItems()).isEmpty();
        assertThat(group.getMissing()).hasSize(1);
    }

    /**
     * Verifies that later portions of a meal prep batch are left out, while the cooking-day entry
     * covers the whole batch.
     */
    @Test
    void shouldPreviewWholeBatchOnPrepDay_andSkipLaterPortions() {
        Ingredient beef = createIngredient("Beef", null, null);
        Meal meal = createMeal(1, List.of(ingredientLine(beef, 120.0)));
        MealPrepBatch batch = new MealPrepBatch();
        batch.setId(UUID.randomUUID());
        batch.setTotalServings(6);

        ScheduledMeal prepDay = createEntry(meal, 1, true);
        prepDay.setBatch(batch);
        prepDay.setPrepDay(true);
        ScheduledMeal laterPortion = createEntry(meal, 1, true);
        laterPortion.setBatch(batch);

        stubEntry(prepDay);
        stubEntry(laterPortion);
        stubPantry(List.of(createPantryItem(beef, 1000.0, "g", null)));

        PantryConsumptionPreviewRequest request = new PantryConsumptionPreviewRequest();
        request.setScheduledMealIds(List.of(prepDay.getId(), laterPortion.getId()));

        PantryConsumptionPreviewResponse response = pantryConsumptionService.preview(request, user);

        assertThat(response.getGroups()).hasSize(1);
        assertThat(response.getGroups().get(0).getBatchServings()).isEqualTo(6.0);
        assertThat(response.getGroups().get(0).getItems().get(0).getDeductGrams()).isEqualTo(720.0);
    }

    /**
     * Verifies that a diary entry that is not saved yet can be previewed from its meal and servings.
     */
    @Test
    void shouldPreviewDraftIngredientEntry() {
        Ingredient apple = createIngredient("Apple", 150.0, null);
        when(ingredientRepository.findById(apple.getId())).thenReturn(Optional.of(apple));
        stubPantry(List.of(createPantryItem(apple, 4.0, "szt", null)));

        PantryConsumptionPreviewRequest request = new PantryConsumptionPreviewRequest();
        request.setIngredientId(apple.getId());
        request.setServings(150.0);

        PantryConsumptionPreviewResponse.Group group = pantryConsumptionService.preview(request, user).getGroups().get(0);

        assertThat(group.getScheduledMealId()).isNull();
        assertThat(group.getItems().get(0).getStockGrams()).isEqualTo(600.0);
        assertThat(group.getItems().get(0).getDeductGrams()).isEqualTo(150.0);
    }

    /**
     * Verifies that a meal about to be added with changed ingredients is previewed
     * from those ingredients instead of the recipe.
     */
    @Test
    void shouldPreviewDraftMealWithChangedIngredients() {
        Ingredient oats = createIngredient("Oats", null, null);
        Ingredient honey = createIngredient("Honey", null, null);
        Meal meal = createMeal(1, List.of(ingredientLine(oats, 60.0), ingredientLine(honey, 20.0)));
        when(mealRepository.findById(meal.getId())).thenReturn(Optional.of(meal));
        when(ingredientRepository.findById(oats.getId())).thenReturn(Optional.of(oats));
        stubPantry(List.of(createPantryItem(oats, 500.0, "g", null), createPantryItem(honey, 300.0, "g", null)));

        ScheduledMealIngredientRequest changedOats = new ScheduledMealIngredientRequest();
        changedOats.setIngredientId(oats.getId());
        changedOats.setGramsPerServing(40.0);

        PantryConsumptionPreviewRequest request = new PantryConsumptionPreviewRequest();
        request.setMealId(meal.getId());
        request.setServings(2.0);
        request.setIngredients(List.of(changedOats));

        PantryConsumptionPreviewResponse.Group group = pantryConsumptionService.preview(request, user).getGroups().get(0);

        // Honey was removed from this entry, so only 80 g of oats are taken
        assertThat(group.getItems()).singleElement().satisfies(item -> {
            assertThat(item.getName()).isEqualTo("Oats");
            assertThat(item.getDeductGrams()).isEqualTo(80.0);
        });
    }

    /**
     * Verifies that stock is taken from the earliest-expiring row first, that a row reaching zero
     * is removed, that rows in pieces are converted through grams, and that every deduction is recorded.
     */
    @Test
    void shouldDeductEarliestExpiringStockFirst_withUnitConversion() {
        Ingredient apple = createIngredient("Apple", 150.0, null);
        Meal meal = createMeal(1, List.of(ingredientLine(apple, 300.0)));
        ScheduledMeal entry = createEntry(meal, 1, true);

        PantryItem soon = createPantryItem(apple, 1.0, "szt", LocalDate.now().plusDays(1));
        PantryItem later = createPantryItem(apple, 4.0, "szt", LocalDate.now().plusDays(10));

        stubEntry(entry);
        stubPantry(List.of(soon, later));

        PantryConsumeRequest request = new PantryConsumeRequest();
        request.setScheduledMealIds(List.of(entry.getId()));

        PantryConsumeResponse response = pantryConsumptionService.consume(request, user);

        assertThat(response.getDeductedCount()).isEqualTo(1);
        verify(pantryItemRepository).delete(soon);
        assertThat(later.getAmount()).isEqualTo(3.0);

        ArgumentCaptor<PantryDeduction> captor = ArgumentCaptor.forClass(PantryDeduction.class);
        verify(pantryDeductionRepository, times(2)).save(captor.capture());
        assertThat(captor.getAllValues()).extracting(PantryDeduction::getAmount).containsExactly(1.0, 1.0);
        assertThat(captor.getAllValues()).extracting(PantryDeduction::getUnit).containsOnly("szt");
        assertThat(captor.getAllValues().get(0).getExpirationDate()).isEqualTo(soon.getExpirationDate());
    }

    /**
     * Verifies that ingredients the user unchecked stay in the pantry.
     */
    @Test
    void shouldKeepSkippedIngredientsInPantry() {
        Ingredient oats = createIngredient("Oats", null, null);
        Ingredient cinnamon = createIngredient("Cinnamon", null, null);
        Meal meal = createMeal(1, List.of(ingredientLine(oats, 60.0), ingredientLine(cinnamon, 2.0)));
        ScheduledMeal entry = createEntry(meal, 1, true);

        PantryItem oatsRow = createPantryItem(oats, 500.0, "g", null);
        PantryItem cinnamonRow = createPantryItem(cinnamon, 40.0, "g", null);

        stubEntry(entry);
        stubPantry(List.of(oatsRow, cinnamonRow));

        PantryConsumeRequest.Skipped skipped = new PantryConsumeRequest.Skipped();
        skipped.setScheduledMealId(entry.getId());
        skipped.setIngredientId(cinnamon.getId());
        PantryConsumeRequest request = new PantryConsumeRequest();
        request.setScheduledMealIds(List.of(entry.getId()));
        request.setSkipped(List.of(skipped));

        pantryConsumptionService.consume(request, user);

        assertThat(oatsRow.getAmount()).isEqualTo(440.0);
        assertThat(cinnamonRow.getAmount()).isEqualTo(40.0);
    }

    /**
     * Verifies that an entry already taken out of the pantry is not deducted a second time.
     */
    @Test
    void shouldNotDeductTwice() {
        Ingredient oats = createIngredient("Oats", null, null);
        Meal meal = createMeal(1, List.of(ingredientLine(oats, 60.0)));
        ScheduledMeal entry = createEntry(meal, 1, true);

        stubEntry(entry);
        stubPantry(List.of(createPantryItem(oats, 500.0, "g", null)));
        when(pantryDeductionRepository.existsByScheduledMealId(entry.getId())).thenReturn(true);

        PantryConsumeRequest request = new PantryConsumeRequest();
        request.setScheduledMealIds(List.of(entry.getId()));

        PantryConsumeResponse response = pantryConsumptionService.consume(request, user);

        assertThat(response.getDeductedCount()).isZero();
        verify(pantryDeductionRepository, never()).save(any());
    }

    /**
     * Verifies that only meals already in the diary can be taken out of the pantry.
     */
    @Test
    void shouldThrowIllegalArgumentException_whenEntryIsNotInDiary() {
        Ingredient oats = createIngredient("Oats", null, null);
        ScheduledMeal entry = createEntry(createMeal(1, List.of(ingredientLine(oats, 60.0))), 1, false);

        stubEntry(entry);
        when(pantryRepository.findByUserId(user.getId())).thenReturn(Optional.of(pantry));

        PantryConsumeRequest request = new PantryConsumeRequest();
        request.setScheduledMealIds(List.of(entry.getId()));

        assertThatThrownBy(() -> pantryConsumptionService.consume(request, user))
                .isInstanceOf(IllegalArgumentException.class);
    }

    /**
     * Verifies that restoring gives every recorded amount back to the pantry, with its unit
     * and expiration date, and removes the records.
     */
    @Test
    void shouldReturnRecordedStockToPantry_onRestore() {
        Ingredient apple = createIngredient("Apple", 150.0, null);
        ScheduledMeal entry = createEntry(createMeal(1, List.of(ingredientLine(apple, 150.0))), 1, true);

        PantryDeduction deduction = new PantryDeduction();
        deduction.setScheduledMeal(entry);
        deduction.setIngredient(apple);
        deduction.setAmount(1.0);
        deduction.setUnit("szt");
        deduction.setExpirationDate(LocalDate.of(2026, 12, 20));

        when(pantryDeductionRepository.findByScheduledMealId(entry.getId())).thenReturn(List.of(deduction));

        pantryConsumptionService.restore(entry);

        ArgumentCaptor<PantryItemRequest> captor = ArgumentCaptor.forClass(PantryItemRequest.class);
        verify(pantryService).addItem(captor.capture(), eq(user));
        assertThat(captor.getValue().getIngredientId()).isEqualTo(apple.getId());
        assertThat(captor.getValue().getAmount()).isEqualTo(1.0);
        assertThat(captor.getValue().getUnit()).isEqualTo("szt");
        assertThat(captor.getValue().getExpirationDate()).isEqualTo(LocalDate.of(2026, 12, 20));
        verify(pantryDeductionRepository).deleteAll(List.of(deduction));
    }

    private void stubEntry(ScheduledMeal entry) {
        when(scheduledMealRepository.findByIdAndUserId(entry.getId(), user.getId())).thenReturn(Optional.of(entry));
    }

    private void stubPantry(List<PantryItem> items) {
        when(pantryRepository.findByUserId(user.getId())).thenReturn(Optional.of(pantry));
        when(pantryItemRepository.findAllByPantryIdOrderByExpirationDate(pantry.getId()))
                .thenReturn(new ArrayList<>(items));
    }

    private Ingredient createIngredient(String name, Double pieceWeightG, Double packageWeightG) {
        Ingredient ingredient = new Ingredient();
        ingredient.setId(UUID.randomUUID());
        ingredient.setName(name);
        ingredient.setPieceWeightG(pieceWeightG);
        ingredient.setPackageWeightG(packageWeightG);
        return ingredient;
    }

    private MealIngredient ingredientLine(Ingredient ingredient, double weightG) {
        MealIngredient line = new MealIngredient();
        line.setIngredient(ingredient);
        line.setWeightG(weightG);
        return line;
    }

    private Meal createMeal(int defaultServings, List<MealIngredient> lines) {
        Meal meal = new Meal();
        meal.setId(UUID.randomUUID());
        meal.setName("Test meal");
        meal.setDefaultServings(defaultServings);
        meal.setPublic(true);
        lines.forEach(line -> line.setMeal(meal));
        meal.setIngredients(lines);
        return meal;
    }

    private ScheduledMeal createEntry(Meal meal, double servings, boolean eaten) {
        ScheduledMeal entry = new ScheduledMeal();
        entry.setId(UUID.randomUUID());
        entry.setUser(user);
        entry.setMeal(meal);
        entry.setServings(servings);
        entry.setEaten(eaten);
        entry.setMealType(MealTypeEnum.BREAKFAST);
        entry.setScheduledDate(LocalDate.now());
        return entry;
    }

    private PantryItem createPantryItem(Ingredient ingredient, double amount, String unit, LocalDate expirationDate) {
        PantryItem item = new PantryItem();
        item.setId(UUID.randomUUID());
        item.setPantry(pantry);
        item.setIngredient(ingredient);
        item.setAmount(amount);
        item.setUnit(unit);
        item.setExpirationDate(expirationDate);
        return item;
    }
}
