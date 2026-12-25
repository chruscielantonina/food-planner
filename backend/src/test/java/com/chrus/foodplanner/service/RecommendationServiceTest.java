package com.chrus.foodplanner.service;

import com.chrus.foodplanner.dto.*;
import com.chrus.foodplanner.exception.ResourceNotFoundException;
import com.chrus.foodplanner.model.*;
import com.chrus.foodplanner.model.enums.DieteticGoalEnum;
import com.chrus.foodplanner.model.enums.MealTypeEnum;
import com.chrus.foodplanner.repository.*;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InOrder;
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
 * Unit tests for {@link RecommendationService}, verifying meal plan preview generation,
 * exclusion filtering, plan persistence with overwrite/skip behavior, and single-meal recommendations.
 */
@ExtendWith(MockitoExtension.class)
class RecommendationServiceTest {

    @Mock
    private MealRepository mealRepository;

    @Mock
    private DieteticProfileRepository dieteticProfileRepository;

    @Mock
    private UserExclusionRepository userExclusionRepository;

    @Mock
    private PantryRepository pantryRepository;

    @Mock
    private PantryItemRepository pantryItemRepository;

    @Mock
    private ScheduledMealRepository scheduledMealRepository;

    @Mock
    private ScheduledMealService scheduledMealService;

    @InjectMocks
    private RecommendationService recommendationService;

    /**
     * Verifies that generating a plan preview throws {@link IllegalArgumentException}
     * when dateFrom is after dateTo.
     */
    @Test
    void shouldThrowIllegalArgumentException_whenDateFromIsAfterDateTo() {
        User user = createUser();
        MealPlanGenerateRequest request = new MealPlanGenerateRequest();
        request.setDateFrom(LocalDate.of(2026, 12, 10));
        request.setDateTo(LocalDate.of(2026, 12, 5));

        assertThatThrownBy(() -> recommendationService.generatePlanPreview(request, user))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessage("dateFrom cannot be after dateTo.");
    }

    /**
     * Verifies that generating a plan preview throws {@link IllegalArgumentException}
     * when the requested date range exceeds 31 days.
     */
    @Test
    void shouldThrowIllegalArgumentException_whenPlanRangeExceeds31Days() {
        User user = createUser();
        MealPlanGenerateRequest request = new MealPlanGenerateRequest();
        request.setDateFrom(LocalDate.of(2026, 12, 1));
        request.setDateTo(LocalDate.of(2027, 1, 5));

        assertThatThrownBy(() -> recommendationService.generatePlanPreview(request, user))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessage("Plan generation range cannot exceed 31 days.");
    }

    /**
     * Verifies that generating a plan preview throws {@link IllegalArgumentException}
     * when all available meals are filtered out by user exclusions.
     */
    @Test
    void shouldThrowIllegalArgumentException_whenAllMealsAreExcluded() {
        User user = createUser();
        Ingredient peanuts = createIngredient("Peanuts", 550.0, 25.0, 45.0, 15.0);
        Meal meal = createMeal("Peanut Bowl", peanuts, 100.0);

        UserExclusion exclusion = new UserExclusion();
        exclusion.setUser(user);
        exclusion.setIngredient(peanuts);

        MealPlanGenerateRequest request = new MealPlanGenerateRequest();
        request.setDateFrom(LocalDate.of(2026, 12, 2));
        request.setDateTo(LocalDate.of(2026, 12, 2));

        when(mealRepository.findAllAvailableForUser(user)).thenReturn(List.of(meal));
        when(userExclusionRepository.findByUserId(user.getId())).thenReturn(List.of(exclusion));

        assertThatThrownBy(() -> recommendationService.generatePlanPreview(request, user))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessage("No eligible meals remain after applying user exclusions.");
    }

    /**
     * Verifies that generating a one-day plan preview selects distinct meals across requested slots
     * and adds a default-target warning when the user has no dietetic profile.
     */
    @Test
    void shouldGeneratePlanPreviewWithDefaultTargetWarning_whenProfileMissing() {
        User user = createUser();
        LocalDate date = LocalDate.of(2026, 12, 2);

        Meal oatmeal = createMeal("Oatmeal", createIngredient("Oats", 350.0, 12.0, 7.0, 60.0), 150.0);
        Meal chicken = createMeal("Chicken Bowl", createIngredient("Chicken", 200.0, 30.0, 5.0, 10.0), 300.0);

        MealPlanGenerateRequest request = new MealPlanGenerateRequest();
        request.setDateFrom(date);
        request.setDateTo(date);
        request.setMealTypes(List.of(MealTypeEnum.BREAKFAST, MealTypeEnum.LUNCH));
        request.setPrioritizePantry(false);

        when(mealRepository.findAllAvailableForUser(user)).thenReturn(List.of(oatmeal, chicken));
        when(userExclusionRepository.findByUserId(user.getId())).thenReturn(List.of());
        when(dieteticProfileRepository.findByUserId(user.getId())).thenReturn(Optional.empty());
        when(scheduledMealRepository.findByUserIdAndScheduledDateBetweenOrderByScheduledDateAscCreatedAtAsc(
                eq(user.getId()), any(LocalDate.class), any(LocalDate.class))).thenReturn(List.of());

        GeneratedPlanResponse response = recommendationService.generatePlanPreview(request, user);

        assertThat(response.getTotalDays()).isEqualTo(1);
        assertThat(response.getDays()).hasSize(1);
        assertThat(response.getDays().get(0).getMeals()).hasSize(2);
        assertThat(response.getWarnings())
                .anyMatch(w -> w.contains("DieteticProfile not configured"));
    }

    /**
     * Verifies that applying a generated plan skips occupied slots when overwriteExisting is false.
     */
    @Test
    void shouldSkipOccupiedSlots_whenApplyingPlanWithoutOverwrite() {
        User user = createUser();
        LocalDate date = LocalDate.of(2026, 12, 2);
        Meal meal = createMeal("Oatmeal", createIngredient("Oats", 350.0, 12.0, 7.0, 60.0), 100.0);

        ScheduledMeal existing = new ScheduledMeal();
        existing.setId(UUID.randomUUID());
        existing.setUser(user);
        existing.setMeal(meal);
        existing.setScheduledDate(date);
        existing.setMealType(MealTypeEnum.BREAKFAST);

        ApplyMealPlanRequest.PlannedMealItem item = new ApplyMealPlanRequest.PlannedMealItem();
        item.setDate(date);
        item.setMealType(MealTypeEnum.BREAKFAST);
        item.setMealId(meal.getId());
        item.setServings(1.0);

        ApplyMealPlanRequest request = new ApplyMealPlanRequest();
        request.setOverwriteExisting(false);
        request.setItems(List.of(item));

        when(mealRepository.findAllAvailableForUser(user)).thenReturn(List.of(meal));
        when(scheduledMealRepository.findByUserIdAndScheduledDateBetweenOrderByScheduledDateAscCreatedAtAsc(
                user.getId(), date, date)).thenReturn(List.of(existing));
        when(scheduledMealRepository.saveAll(anyList())).thenReturn(List.of());

        ApplyMealPlanResponse response = recommendationService.applyGeneratedPlan(request, user);

        assertThat(response.getSavedCount()).isZero();
        assertThat(response.getSkippedCount()).isEqualTo(1);
        assertThat(response.getReplacedCount()).isZero();
        verify(scheduledMealRepository, never()).deleteAll(anyList());
        verify(scheduledMealService, never()).releaseResources(any());
    }

    /**
     * Verifies that replacing an entry with a plan returns its batch servings and pantry products
     * before the entry is deleted.
     */
    @Test
    void shouldReleaseResourcesOfReplacedEntries_whenApplyingPlanWithOverwrite() {
        User user = createUser();
        LocalDate date = LocalDate.of(2026, 12, 2);
        Meal meal = createMeal("Oatmeal", createIngredient("Oats", 350.0, 12.0, 7.0, 60.0), 100.0);

        ScheduledMeal existing = new ScheduledMeal();
        existing.setId(UUID.randomUUID());
        existing.setUser(user);
        existing.setMeal(meal);
        existing.setScheduledDate(date);
        existing.setMealType(MealTypeEnum.BREAKFAST);

        ApplyMealPlanRequest.PlannedMealItem item = new ApplyMealPlanRequest.PlannedMealItem();
        item.setDate(date);
        item.setMealType(MealTypeEnum.BREAKFAST);
        item.setMealId(meal.getId());
        item.setServings(1.0);

        ApplyMealPlanRequest request = new ApplyMealPlanRequest();
        request.setOverwriteExisting(true);
        request.setItems(List.of(item));

        when(mealRepository.findAllAvailableForUser(user)).thenReturn(List.of(meal));
        when(scheduledMealRepository.findByUserIdAndScheduledDateBetweenOrderByScheduledDateAscCreatedAtAsc(
                user.getId(), date, date)).thenReturn(List.of(existing));
        when(scheduledMealRepository.saveAll(anyList())).thenAnswer(invocation -> invocation.getArgument(0));

        ApplyMealPlanResponse response = recommendationService.applyGeneratedPlan(request, user);

        assertThat(response.getReplacedCount()).isEqualTo(1);
        InOrder order = inOrder(scheduledMealService, scheduledMealRepository);
        order.verify(scheduledMealService).releaseResources(existing);
        order.verify(scheduledMealRepository).deleteAll(List.of(existing));
    }

    /**
     * Verifies that applying a generated plan throws {@link ResourceNotFoundException}
     * when a referenced meal is not accessible to the user.
     */
    @Test
    void shouldThrowResourceNotFoundException_whenApplyingPlanWithMissingMeal() {
        User user = createUser();
        UUID missingMealId = UUID.randomUUID();

        ApplyMealPlanRequest.PlannedMealItem item = new ApplyMealPlanRequest.PlannedMealItem();
        item.setDate(LocalDate.of(2026, 12, 2));
        item.setMealType(MealTypeEnum.LUNCH);
        item.setMealId(missingMealId);

        ApplyMealPlanRequest request = new ApplyMealPlanRequest();
        request.setItems(List.of(item));

        when(mealRepository.findAllAvailableForUser(user)).thenReturn(List.of());
        when(scheduledMealRepository.findByUserIdAndScheduledDateBetweenOrderByScheduledDateAscCreatedAtAsc(
                eq(user.getId()), any(LocalDate.class), any(LocalDate.class))).thenReturn(List.of());

        assertThatThrownBy(() -> recommendationService.applyGeneratedPlan(request, user))
                .isInstanceOf(ResourceNotFoundException.class)
                .hasMessage("Meal not found or not accessible: " + missingMealId);
    }

    /**
     * Verifies that recommending a single meal throws {@link ResourceNotFoundException}
     * when replaceScheduledMealId does not exist or belongs to another user.
     */
    @Test
    void shouldThrowResourceNotFoundException_whenReplaceScheduledMealNotFound() {
        User user = createUser();
        UUID missingReplaceId = UUID.randomUUID();

        SingleMealRecommendationRequest request = new SingleMealRecommendationRequest();
        request.setDate(LocalDate.of(2026, 12, 2));
        request.setMealType(MealTypeEnum.DINNER);
        request.setReplaceScheduledMealId(missingReplaceId);

        when(scheduledMealRepository.findById(missingReplaceId)).thenReturn(Optional.empty());

        assertThatThrownBy(() -> recommendationService.recommendSingleMeal(request, user))
                .isInstanceOf(ResourceNotFoundException.class)
                .hasMessage("Scheduled meal not found: " + missingReplaceId);
    }

    /**
     * Verifies that recommending a single meal calculates remaining daily calories
     * based on already scheduled meals and returns ranked candidates.
     */
    @Test
    void shouldRecommendSingleMealBasedOnRemainingDailyCalories() {
        User user = createUser();
        LocalDate date = LocalDate.of(2026, 12, 2);

        DieteticProfile profile = new DieteticProfile();
        profile.setUser(user);
        profile.setDieteticGoal(DieteticGoalEnum.MAINTAIN);
        profile.setTargetCalories(2000);
        profile.setTargetProteinG(120.0);
        profile.setTargetFatsG(65.0);
        profile.setTargetCarbsG(230.0);
        profile.setPreferredMealTypes(List.of(MealTypeEnum.BREAKFAST, MealTypeEnum.LUNCH));

        Meal breakfast = createMeal("Oatmeal", createIngredient("Oats", 400.0, 12.0, 7.0, 60.0), 150.0);
        Meal lunch = createMeal("Salmon", createIngredient("Salmon", 250.0, 22.0, 15.0, 5.0), 300.0);

        ScheduledMeal alreadyScheduled = new ScheduledMeal();
        alreadyScheduled.setId(UUID.randomUUID());
        alreadyScheduled.setUser(user);
        alreadyScheduled.setMeal(breakfast);
        alreadyScheduled.setMealType(MealTypeEnum.BREAKFAST);
        alreadyScheduled.setServings(1.0);

        SingleMealRecommendationRequest request = new SingleMealRecommendationRequest();
        request.setDate(date);
        request.setMealType(MealTypeEnum.LUNCH);
        request.setPrioritizePantry(false);

        when(mealRepository.findAllAvailableForUser(user)).thenReturn(List.of(breakfast, lunch));
        when(userExclusionRepository.findByUserId(user.getId())).thenReturn(List.of());
        when(dieteticProfileRepository.findByUserId(user.getId())).thenReturn(Optional.of(profile));
        when(scheduledMealRepository.findByUserIdAndScheduledDateBetweenOrderByScheduledDateAscCreatedAtAsc(
                user.getId(), date, date)).thenReturn(List.of(alreadyScheduled));
        when(scheduledMealRepository.findByUserIdAndScheduledDateBetweenOrderByScheduledDateAscCreatedAtAsc(
                user.getId(), date.minusDays(7), date.minusDays(1))).thenReturn(List.of());

        SingleMealRecommendationResponse response = recommendationService.recommendSingleMeal(request, user);

        assertThat(response.getDailyTargetCalories()).isEqualTo(2000.0);
        assertThat(response.getAlreadyScheduledCalories()).isEqualTo(600.0);
        assertThat(response.getRemainingDailyCalories()).isEqualTo(1400.0);
        assertThat(response.getRecommendations()).hasSize(1);
        assertThat(response.getRecommendations().get(0).getMealName()).isEqualTo("Salmon");
    }

    /**
     * Verifies that regenerating a single day with excludeMealIds returns a different meal,
     * and that a slot falls back to its full pool with a warning when every meal is excluded.
     */
    @Test
    void shouldSkipExcludedMeals_whenRegeneratingDay() {
        User user = createUser();
        LocalDate date = LocalDate.of(2026, 12, 2);

        Meal oatmeal = createMeal("Oatmeal", createIngredient("Oats", 350.0, 12.0, 7.0, 60.0), 150.0);
        Meal omelette = createMeal("Omelette", createIngredient("Eggs", 150.0, 12.0, 10.0, 1.0), 200.0);
        Meal yoghurt = createMeal("Yoghurt Bowl", createIngredient("Yoghurt", 100.0, 5.0, 3.0, 12.0), 300.0);

        when(mealRepository.findAllAvailableForUser(user)).thenReturn(List.of(oatmeal, omelette, yoghurt));
        when(userExclusionRepository.findByUserId(user.getId())).thenReturn(List.of());
        when(dieteticProfileRepository.findByUserId(user.getId())).thenReturn(Optional.empty());
        when(scheduledMealRepository.findByUserIdAndScheduledDateBetweenOrderByScheduledDateAscCreatedAtAsc(
                eq(user.getId()), any(LocalDate.class), any(LocalDate.class))).thenReturn(List.of());

        MealPlanGenerateRequest request = new MealPlanGenerateRequest();
        request.setDateFrom(date);
        request.setDateTo(date);
        request.setMealTypes(List.of(MealTypeEnum.BREAKFAST));
        request.setPrioritizePantry(false);

        UUID first = recommendationService.generatePlanPreview(request, user)
                .getDays().get(0).getMeals().get(0).getMealId();

        request.setExcludeMealIds(List.of(first));
        UUID second = recommendationService.generatePlanPreview(request, user)
                .getDays().get(0).getMeals().get(0).getMealId();

        request.setExcludeMealIds(List.of(first, second));
        UUID third = recommendationService.generatePlanPreview(request, user)
                .getDays().get(0).getMeals().get(0).getMealId();

        assertThat(second).isNotEqualTo(first);
        assertThat(third).isNotIn(first, second);

        request.setExcludeMealIds(List.of(oatmeal.getId(), omelette.getId(), yoghurt.getId()));
        GeneratedPlanResponse fallback = recommendationService.generatePlanPreview(request, user);

        assertThat(fallback.getDays().get(0).getMeals()).hasSize(1);
        assertThat(fallback.getWarnings()).anyMatch(w -> w.contains("No other meals available"));
    }

    /**
     * Verifies that meals placed on other days of the unsaved preview lower their recency score.
     */
    @Test
    void shouldLowerRecencyScore_forMealsUsedOnOtherPreviewDays() {
        User user = createUser();
        LocalDate date = LocalDate.of(2026, 12, 2);

        Meal oatmeal = createMeal("Oatmeal", createIngredient("Oats", 350.0, 12.0, 7.0, 60.0), 150.0);

        when(mealRepository.findAllAvailableForUser(user)).thenReturn(List.of(oatmeal));
        when(userExclusionRepository.findByUserId(user.getId())).thenReturn(List.of());
        when(dieteticProfileRepository.findByUserId(user.getId())).thenReturn(Optional.empty());
        when(scheduledMealRepository.findByUserIdAndScheduledDateBetweenOrderByScheduledDateAscCreatedAtAsc(
                eq(user.getId()), any(LocalDate.class), any(LocalDate.class))).thenReturn(List.of());

        MealPlanGenerateRequest request = new MealPlanGenerateRequest();
        request.setDateFrom(date);
        request.setDateTo(date);
        request.setMealTypes(List.of(MealTypeEnum.BREAKFAST));
        request.setPrioritizePantry(false);

        double withoutContext = recommendationService.generatePlanPreview(request, user)
                .getDays().get(0).getMeals().get(0).getRecencyScore();

        MealPlanGenerateRequest.PlannedMealContext nextDay = new MealPlanGenerateRequest.PlannedMealContext();
        nextDay.setDate(date.plusDays(1));
        nextDay.setMealId(oatmeal.getId());
        request.setContextMeals(List.of(nextDay));

        double withContext = recommendationService.generatePlanPreview(request, user)
                .getDays().get(0).getMeals().get(0).getRecencyScore();

        assertThat(withContext).isLessThan(withoutContext);
    }

    /**
     * Verifies that the day selection penalises excess fat in the day total, even when the fatty meal
     * has the better per-meal score.
     */
    @Test
    void shouldPreferBalancedDay_whenFattyMealHasBetterMealScore() {
        User user = createUser();
        LocalDate date = LocalDate.of(2026, 12, 2);

        // Both meals have 1000 kcal; at 2 servings the fatty one gives 100 g fat vs the default 65 g target
        Meal creamyPasta = createMeal("Creamy Pasta", createIngredient("Cream Pasta Base", 100.0, 6.0, 5.0, 7.75), 1000.0);
        Meal proteinBowl = createMeal("Protein Bowl", createIngredient("Turkey", 100.0, 12.25, 2.5, 7.125), 1000.0);

        when(mealRepository.findAllAvailableForUser(user)).thenReturn(List.of(creamyPasta, proteinBowl));
        when(userExclusionRepository.findByUserId(user.getId())).thenReturn(List.of());
        when(dieteticProfileRepository.findByUserId(user.getId())).thenReturn(Optional.empty());
        when(scheduledMealRepository.findByUserIdAndScheduledDateBetweenOrderByScheduledDateAscCreatedAtAsc(
                eq(user.getId()), any(LocalDate.class), any(LocalDate.class))).thenReturn(List.of());

        MealPlanGenerateRequest request = new MealPlanGenerateRequest();
        request.setDateFrom(date);
        request.setDateTo(date);
        request.setMealTypes(List.of(MealTypeEnum.BREAKFAST));
        request.setPrioritizePantry(false);

        GeneratedPlanResponse response = recommendationService.generatePlanPreview(request, user);
        GeneratedDayPlanResponse day = response.getDays().get(0);

        assertThat(day.getMeals().get(0).getMealId()).isEqualTo(proteinBowl.getId());
        assertThat(day.getTotalFats()).isLessThanOrEqualTo(65.0);
    }

    /**
     * Verifies that a weight-loss plan rejects a day that goes noticeably over the calorie target,
     * even when it fits within the symmetric tolerance and has the better score.
     */
    @Test
    void shouldStayUnderCalorieTarget_whenGoalIsLoseWeight() {
        User user = createUser();
        Meal over = createMeal("Big Bowl", createIngredient("Rice Mix A", 100.0, 5.0, 3.35, 12.5), 2160.0);
        Meal under = createMeal("Small Bowl", createIngredient("Rice Mix B", 100.0, 5.0, 3.35, 12.5), 1800.0);

        GeneratedPlanResponse response = generateFixedServingDay(user, DieteticGoalEnum.LOSE_WEIGHT, over, under);

        assertThat(response.getDays().get(0).getMeals().get(0).getMealId()).isEqualTo(under.getId());
        assertThat(response.getDays().get(0).getTotalCalories()).isLessThanOrEqualTo(2000.0);
    }

    /**
     * Verifies that a weight-gain plan rejects a day that falls noticeably under the calorie target.
     */
    @Test
    void shouldGoOverCalorieTarget_whenGoalIsGainWeight() {
        User user = createUser();
        Meal under = createMeal("Small Bowl", createIngredient("Rice Mix A", 100.0, 5.0, 3.35, 12.5), 1840.0);
        Meal over = createMeal("Big Bowl", createIngredient("Rice Mix B", 100.0, 5.0, 3.35, 12.5), 2200.0);

        GeneratedPlanResponse response = generateFixedServingDay(user, DieteticGoalEnum.GAIN_WEIGHT, under, over);

        assertThat(response.getDays().get(0).getMeals().get(0).getMealId()).isEqualTo(over.getId());
        assertThat(response.getDays().get(0).getTotalCalories()).isGreaterThanOrEqualTo(2000.0);
    }

    private GeneratedPlanResponse generateFixedServingDay(User user, DieteticGoalEnum goal, Meal... meals) {
        DieteticProfile profile = new DieteticProfile();
        profile.setDieteticGoal(goal);
        profile.setTargetCalories(2000);
        profile.setTargetProteinG(100.0);
        profile.setTargetFatsG(67.0);
        profile.setTargetCarbsG(250.0);

        when(mealRepository.findAllAvailableForUser(user)).thenReturn(List.of(meals));
        when(userExclusionRepository.findByUserId(user.getId())).thenReturn(List.of());
        when(dieteticProfileRepository.findByUserId(user.getId())).thenReturn(Optional.of(profile));
        when(scheduledMealRepository.findByUserIdAndScheduledDateBetweenOrderByScheduledDateAscCreatedAtAsc(
                eq(user.getId()), any(LocalDate.class), any(LocalDate.class))).thenReturn(List.of());

        LocalDate date = LocalDate.of(2026, 12, 2);
        MealPlanGenerateRequest request = new MealPlanGenerateRequest();
        request.setDateFrom(date);
        request.setDateTo(date);
        request.setMealTypes(List.of(MealTypeEnum.BREAKFAST));
        request.setPrioritizePantry(false);
        request.setAutoScaleServings(false);
        request.setServingsPerMeal(1.0);
        request.setCalorieTolerancePercent(15);
        return recommendationService.generatePlanPreview(request, user);
    }

    /**
     * Verifies that a pantry product covering only part of the needed amount gives partial pantry points
     * and no Zero Waste match.
     */
    @Test
    void shouldNotMatchPantryProduct_whenStockIsTooSmallForMeal() {
        User user = createUser();
        LocalDate date = LocalDate.now();
        Ingredient basil = createIngredient("Basil", 25.0, 3.0, 0.5, 3.0);
        Meal salad = createMeal("Basil Salad", basil, 20.0);
        mockPantry(user, pantryItem(basil, 5.0, "g", date.plusDays(1)));

        GeneratedPlanResponse response = generateWithPantry(user, date, List.of(salad), List.of(MealTypeEnum.BREAKFAST));

        GeneratedMealSlotResponse slot = response.getDays().get(0).getMeals().get(0);
        assertThat(slot.getMatchedPantryIngredients()).isEmpty();
        assertThat(slot.getExpiringSoonIngredients()).isEmpty();
        // 5 g of 20 g: a quarter of coverage (15) and a quarter of urgency (10)
        assertThat(slot.getPantryScore()).isEqualTo(6.3);
    }

    /**
     * Verifies that two meals of the same day do not both count on the same pantry stock:
     * only the earlier meal gets the Zero Waste match when the stock is enough for one of them.
     */
    @Test
    void shouldMatchSharedPantryProductOnlyOnce_whenStockIsEnoughForOneMeal() {
        User user = createUser();
        LocalDate date = LocalDate.now();
        Ingredient basil = createIngredient("Basil", 25.0, 3.0, 0.5, 3.0);
        Meal toast = createMeal("Basil Toast", basil, 5.0);
        Meal caprese = createMeal("Caprese", basil, 5.0);
        mockPantry(user, pantryItem(basil, 6.0, "g", date.plusDays(1)));

        GeneratedPlanResponse response = generateWithPantry(user, date, List.of(toast, caprese),
                List.of(MealTypeEnum.BREAKFAST, MealTypeEnum.DINNER));

        List<GeneratedMealSlotResponse> meals = response.getDays().get(0).getMeals();
        assertThat(meals).hasSize(2);
        assertThat(meals.get(0).getExpiringSoonIngredients()).containsExactly("Basil");
        assertThat(meals.get(1).getExpiringSoonIngredients()).isEmpty();
        assertThat(meals.get(1).getMatchedPantryIngredients()).isEmpty();
    }

    /**
     * Verifies that pantry stock kept in pieces is converted to grams with the product's piece weight.
     */
    @Test
    void shouldConvertPantryPiecesToGrams_whenCheckingStock() {
        User user = createUser();
        LocalDate date = LocalDate.now();
        Ingredient egg = createIngredient("Egg", 140.0, 12.5, 10.0, 0.5);
        egg.setPieceWeightG(50.0);
        Meal omelette = createMeal("Omelette", egg, 150.0);

        mockPantry(user, pantryItem(egg, 2.0, "szt.", null));
        GeneratedMealSlotResponse tooFew = generateWithPantry(user, date, List.of(omelette),
                List.of(MealTypeEnum.BREAKFAST)).getDays().get(0).getMeals().get(0);

        mockPantry(user, pantryItem(egg, 3.0, "szt.", null));
        GeneratedMealSlotResponse enough = generateWithPantry(user, date, List.of(omelette),
                List.of(MealTypeEnum.BREAKFAST)).getDays().get(0).getMeals().get(0);

        assertThat(tooFew.getMatchedPantryIngredients()).isEmpty();
        assertThat(enough.getMatchedPantryIngredients()).containsExactly("Egg");
    }

    private GeneratedPlanResponse generateWithPantry(
            User user,
            LocalDate date,
            List<Meal> meals,
            List<MealTypeEnum> slots) {
        when(mealRepository.findAllAvailableForUser(user)).thenReturn(meals);
        when(userExclusionRepository.findByUserId(user.getId())).thenReturn(List.of());
        when(dieteticProfileRepository.findByUserId(user.getId())).thenReturn(Optional.empty());
        when(scheduledMealRepository.findByUserIdAndScheduledDateBetweenOrderByScheduledDateAscCreatedAtAsc(
                eq(user.getId()), any(LocalDate.class), any(LocalDate.class))).thenReturn(List.of());

        MealPlanGenerateRequest request = new MealPlanGenerateRequest();
        request.setDateFrom(date);
        request.setDateTo(date);
        request.setMealTypes(slots);
        request.setPrioritizePantry(true);
        request.setAutoScaleServings(false);
        request.setServingsPerMeal(1.0);
        return recommendationService.generatePlanPreview(request, user);
    }

    private void mockPantry(User user, PantryItem... items) {
        Pantry pantry = new Pantry();
        pantry.setId(UUID.randomUUID());
        pantry.setUser(user);
        when(pantryRepository.findByUserId(user.getId())).thenReturn(Optional.of(pantry));
        when(pantryItemRepository.findAllByPantryIdOrderByExpirationDate(pantry.getId())).thenReturn(List.of(items));
    }

    private PantryItem pantryItem(Ingredient ingredient, double amount, String unit, LocalDate expirationDate) {
        PantryItem item = new PantryItem();
        item.setId(UUID.randomUUID());
        item.setIngredient(ingredient);
        item.setAmount(amount);
        item.setUnit(unit);
        item.setExpirationDate(expirationDate);
        return item;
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

    private Meal createMeal(String name, Ingredient ingredient, double weightG) {
        Meal meal = new Meal();
        meal.setId(UUID.randomUUID());
        meal.setName(name);
        meal.setDefaultServings(1);
        meal.setLeadingIngredient(ingredient);

        MealIngredient mi = new MealIngredient();
        mi.setMeal(meal);
        mi.setIngredient(ingredient);
        mi.setWeightG(weightG);
        meal.setIngredients(List.of(mi));
        return meal;
    }
}
