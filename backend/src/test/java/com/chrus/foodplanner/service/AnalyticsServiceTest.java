package com.chrus.foodplanner.service;

import com.chrus.foodplanner.dto.*;
import com.chrus.foodplanner.model.*;
import com.chrus.foodplanner.repository.DieteticProfileRepository;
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
import static org.mockito.Mockito.when;

/**
 * Unit tests for {@link AnalyticsService}, verifying daily caloric and macro balance,
 * vitamin RWS deficiency classification, and multi-day period summaries.
 */
@ExtendWith(MockitoExtension.class)
class AnalyticsServiceTest {

    @Mock
    private ScheduledMealRepository scheduledMealRepository;

    @Mock
    private DieteticProfileRepository dieteticProfileRepository;

    @Mock
    private ScheduledMealService scheduledMealService;

    @InjectMocks
    private AnalyticsService analyticsService;

    /**
     * Verifies that daily balance separates eaten and planned totals, calculates remaining
     * targets, and computes target realization percentages.
     */
    @Test
    void shouldComputeDailyBalanceWithEatenAndPlannedTotals() {
        User user = createUser();
        LocalDate date = LocalDate.of(2026, 12, 2);

        DieteticProfile profile = new DieteticProfile();
        profile.setTargetCalories(2000);
        profile.setTargetProteinG(100.0);
        profile.setTargetFatsG(50.0);
        profile.setTargetCarbsG(200.0);

        ScheduledMeal eatenEntry = createIngredientEntry(date, 200.0, true, 250.0, 20.0, 5.0, 30.0);
        ScheduledMeal plannedOnlyEntry = createIngredientEntry(date, 100.0, false, 500.0, 30.0, 15.0, 40.0);

        when(dieteticProfileRepository.findByUserId(user.getId())).thenReturn(Optional.of(profile));
        when(scheduledMealRepository.findByUserIdAndScheduledDateOrderByCreatedAtAsc(user.getId(), date))
                .thenReturn(List.of(eatenEntry, plannedOnlyEntry));
        when(scheduledMealService.mapToResponse(any(ScheduledMeal.class)))
                .thenReturn(ScheduledMealResponse.builder().build());

        DailyBalanceResponse response = analyticsService.getDailyBalance(date, user);

        assertThat(response.isProfileConfigured()).isTrue();
        assertThat(response.getEaten().getCalories()).isEqualTo(500.0);
        assertThat(response.getPlanned().getCalories()).isEqualTo(1000.0);
        assertThat(response.getRemainingToEat().getCalories()).isEqualTo(1500.0);
        assertThat(response.getRemainingToPlan().getCalories()).isEqualTo(1000.0);
        assertThat(response.getEatenPercent().getCalories()).isEqualTo(25.0);
        assertThat(response.getPlannedPercent().getCalories()).isEqualTo(50.0);
        assertThat(response.getMeals()).hasSize(2);
    }

    /**
     * Verifies that an entry added directly in the diary counts as eaten but not as planned.
     */
    @Test
    void shouldLeaveDiaryOnlyEntriesOutOfPlannedTotals() {
        User user = createUser();
        LocalDate date = LocalDate.of(2026, 12, 2);

        ScheduledMeal plannedEntry = createIngredientEntry(date, 100.0, false, 500.0, 30.0, 15.0, 40.0);
        ScheduledMeal diaryOnlyEntry = createIngredientEntry(date, 100.0, true, 200.0, 10.0, 5.0, 20.0);
        diaryOnlyEntry.setAddedInDiary(true);

        when(dieteticProfileRepository.findByUserId(user.getId())).thenReturn(Optional.empty());
        when(scheduledMealRepository.findByUserIdAndScheduledDateOrderByCreatedAtAsc(user.getId(), date))
                .thenReturn(List.of(plannedEntry, diaryOnlyEntry));
        when(scheduledMealService.mapToResponse(any(ScheduledMeal.class)))
                .thenReturn(ScheduledMealResponse.builder().build());

        DailyBalanceResponse response = analyticsService.getDailyBalance(date, user);

        assertThat(response.getPlanned().getCalories()).isEqualTo(500.0);
        assertThat(response.getEaten().getCalories()).isEqualTo(200.0);
        assertThat(response.getMeals()).hasSize(2);
    }

    /**
     * Verifies that vitamin analytics classifies intake into DEFICIENT, OPTIMAL, and HIGH
     * based on RWS thresholds and lists deficient vitamin names.
     */
    @Test
    void shouldClassifyVitaminStatusesAndDeficiencies() {
        User user = createUser();
        LocalDate date = LocalDate.of(2026, 12, 2);

        Ingredient fortified = new Ingredient();
        fortified.setId(UUID.randomUUID());
        fortified.setName("Fortified Smoothie");
        fortified.setVitaminA100g(800.0);   // 100% -> OPTIMAL
        fortified.setVitaminC100g(160.0);   // 200% -> HIGH
        fortified.setVitaminD100g(3.0);     // 20%  -> DEFICIENT
        fortified.setVitaminE100g(0.0);     // 0%   -> DEFICIENT
        fortified.setVitaminB12100g(2.4);   // 100% -> OPTIMAL

        ScheduledMeal entry = new ScheduledMeal();
        entry.setScheduledDate(date);
        entry.setIngredient(fortified);
        entry.setServings(100.0);
        entry.setEaten(true);

        when(dieteticProfileRepository.findByUserId(user.getId())).thenReturn(Optional.empty());
        when(scheduledMealRepository.findByUserIdAndScheduledDateBetweenOrderByScheduledDateAscCreatedAtAsc(
                user.getId(), date, date)).thenReturn(List.of(entry));

        VitaminAnalyticsResponse response = analyticsService.getVitaminAnalytics(date, date, user);

        assertThat(response.getTotalDays()).isEqualTo(1);
        assertThat(response.getVitamins()).hasSize(5);
        assertThat(response.getVitamins())
                .extracting(VitaminStatusDto::getCode, VitaminStatusDto::getEatenStatus)
                .containsExactly(
                        org.assertj.core.groups.Tuple.tuple("VITAMIN_A", "OPTIMAL"),
                        org.assertj.core.groups.Tuple.tuple("VITAMIN_C", "HIGH"),
                        org.assertj.core.groups.Tuple.tuple("VITAMIN_D", "DEFICIENT"),
                        org.assertj.core.groups.Tuple.tuple("VITAMIN_E", "DEFICIENT"),
                        org.assertj.core.groups.Tuple.tuple("VITAMIN_B12", "OPTIMAL")
                );
        assertThat(response.getEatenDeficiencies()).containsExactly("Witamina D", "Witamina E");
    }

    /**
     * Verifies that requesting vitamin analytics with dateFrom after dateTo throws {@link IllegalArgumentException}.
     */
    @Test
    void shouldThrowIllegalArgumentException_whenAnalyticsDateRangeIsInvalid() {
        User user = createUser();

        assertThatThrownBy(() -> analyticsService.getVitaminAnalytics(
                LocalDate.of(2026, 12, 10),
                LocalDate.of(2026, 12, 5),
                user))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessage("dateFrom cannot be after dateTo.");
    }

    /**
     * Verifies that requesting a period summary exceeding 90 days throws {@link IllegalArgumentException}.
     */
    @Test
    void shouldThrowIllegalArgumentException_whenAnalyticsRangeExceeds90Days() {
        User user = createUser();

        assertThatThrownBy(() -> analyticsService.getPeriodSummary(
                LocalDate.of(2026, 1, 1),
                LocalDate.of(2026, 5, 1),
                user))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessage("Analytics range cannot exceed 90 days.");
    }

    /**
     * Verifies that period summary includes every calendar day in the range without gaps
     * and computes accurate daily averages and active day counters.
     */
    @Test
    void shouldComputePeriodSummaryWithContinuousDailyBreakdown() {
        User user = createUser();
        LocalDate day1 = LocalDate.of(2026, 12, 1);
        LocalDate day2 = LocalDate.of(2026, 12, 2);
        LocalDate day3 = LocalDate.of(2026, 12, 3);

        ScheduledMeal entryDay1 = createIngredientEntry(day1, 100.0, true, 600.0, 30.0, 20.0, 60.0);
        ScheduledMeal entryDay3 = createIngredientEntry(day3, 100.0, false, 900.0, 45.0, 30.0, 90.0);

        when(dieteticProfileRepository.findByUserId(user.getId())).thenReturn(Optional.empty());
        when(scheduledMealRepository.findByUserIdAndScheduledDateBetweenOrderByScheduledDateAscCreatedAtAsc(
                user.getId(), day1, day3)).thenReturn(List.of(entryDay1, entryDay3));

        PeriodSummaryResponse response = analyticsService.getPeriodSummary(day1, day3, user);

        assertThat(response.getTotalDays()).isEqualTo(3);
        assertThat(response.getDaysWithPlannedMeals()).isEqualTo(2);
        assertThat(response.getDaysWithEatenMeals()).isEqualTo(1);
        assertThat(response.getPlannedDailyAverage().getCalories()).isEqualTo(500.0);
        assertThat(response.getEatenDailyAverage().getCalories()).isEqualTo(200.0);
        assertThat(response.getDailyBreakdown()).hasSize(3);
        assertThat(response.getDailyBreakdown().get(1).getDate()).isEqualTo(day2);
        assertThat(response.getDailyBreakdown().get(1).getPlannedMealsCount()).isZero();
    }

    private User createUser() {
        User user = new User();
        user.setId(UUID.randomUUID());
        return user;
    }

    private ScheduledMeal createIngredientEntry(
            LocalDate date,
            double grams,
            boolean eaten,
            double kcal100g,
            double protein100g,
            double fats100g,
            double carbs100g) {
        Ingredient ing = new Ingredient();
        ing.setId(UUID.randomUUID());
        ing.setName("Test Food");
        ing.setCalories100g(kcal100g);
        ing.setProtein100g(protein100g);
        ing.setFats100g(fats100g);
        ing.setCarbs100g(carbs100g);

        ScheduledMeal entry = new ScheduledMeal();
        entry.setId(UUID.randomUUID());
        entry.setScheduledDate(date);
        entry.setIngredient(ing);
        entry.setServings(grams);
        entry.setEaten(eaten);
        return entry;
    }
}