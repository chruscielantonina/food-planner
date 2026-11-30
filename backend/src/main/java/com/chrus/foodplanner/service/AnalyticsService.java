package com.chrus.foodplanner.service;

import com.chrus.foodplanner.dto.DailyBalanceResponse;
import com.chrus.foodplanner.dto.MacroTotalsDto;
import com.chrus.foodplanner.dto.ScheduledMealResponse;
import com.chrus.foodplanner.model.*;
import com.chrus.foodplanner.repository.DieteticProfileRepository;
import com.chrus.foodplanner.repository.ScheduledMealRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

/**
 * Service responsible for nutritional analytics, including daily caloric and macronutrient
 * balance monitoring against the user's dietetic profile targets.
 */
@Service
@RequiredArgsConstructor
public class AnalyticsService {

    private static final double DEFAULT_CALORIES = 2000.0;
    private static final double DEFAULT_PROTEIN_G = 120.0;
    private static final double DEFAULT_FATS_G = 65.0;
    private static final double DEFAULT_CARBS_G = 230.0;

    private final ScheduledMealRepository scheduledMealRepository;
    private final DieteticProfileRepository dieteticProfileRepository;
    private final ScheduledMealService scheduledMealService;

    /**
     * Computes the daily energy and macronutrient balance for the specified date.
     * Aggregates both eaten and planned entries from the user's schedule, compares them
     * against {@link DieteticProfile} targets, and calculates remaining-to-consume indicators
     * and completion percentages.
     *
     * @param date        the target calendar date (defaults to today when null)
     * @param currentUser the currently authenticated user
     * @return a {@link DailyBalanceResponse} containing per-meal macros, daily sums, targets, and remaining values
     */
    @Transactional(readOnly = true)
    public DailyBalanceResponse getDailyBalance(LocalDate date, User currentUser) {
        LocalDate targetDate = date != null ? date : LocalDate.now();

        Optional<DieteticProfile> profileOpt = dieteticProfileRepository.findByUserId(currentUser.getId());
        boolean profileConfigured = profileOpt.isPresent() && profileOpt.get().getTargetCalories() > 0;

        MacroTotalsDto targets = profileConfigured
                ? MacroTotalsDto.builder()
                .calories(profileOpt.get().getTargetCalories())
                .protein(round1(profileOpt.get().getTargetProteinG()))
                .fats(round1(profileOpt.get().getTargetFatsG()))
                .carbs(round1(profileOpt.get().getTargetCarbsG()))
                .build()
                : MacroTotalsDto.builder()
                .calories(DEFAULT_CALORIES)
                .protein(DEFAULT_PROTEIN_G)
                .fats(DEFAULT_FATS_G)
                .carbs(DEFAULT_CARBS_G)
                .build();

        List<ScheduledMeal> entries = scheduledMealRepository
                .findByUserIdAndScheduledDateOrderByCreatedAtAsc(currentUser.getId(), targetDate);

        double plannedCal = 0.0, plannedPro = 0.0, plannedFat = 0.0, plannedCarb = 0.0;
        double eatenCal = 0.0, eatenPro = 0.0, eatenFat = 0.0, eatenCarb = 0.0;

        List<ScheduledMealResponse> mealResponses = new ArrayList<>(entries.size());

        for (ScheduledMeal entry : entries) {
            MacroValues values = computeExactMacros(entry);

            plannedCal += values.calories;
            plannedPro += values.protein;
            plannedFat += values.fats;
            plannedCarb += values.carbs;

            if (entry.isEaten()) {
                eatenCal += values.calories;
                eatenPro += values.protein;
                eatenFat += values.fats;
                eatenCarb += values.carbs;
            }

            mealResponses.add(scheduledMealService.mapToResponse(entry));
        }

        MacroTotalsDto planned = buildRoundedTotals(plannedCal, plannedPro, plannedFat, plannedCarb);
        MacroTotalsDto eaten = buildRoundedTotals(eatenCal, eatenPro, eatenFat, eatenCarb);

        MacroTotalsDto remainingToEat = buildRoundedTotals(
                targets.getCalories() - eatenCal,
                targets.getProtein() - eatenPro,
                targets.getFats() - eatenFat,
                targets.getCarbs() - eatenCarb
        );

        MacroTotalsDto remainingToPlan = buildRoundedTotals(
                targets.getCalories() - plannedCal,
                targets.getProtein() - plannedPro,
                targets.getFats() - plannedFat,
                targets.getCarbs() - plannedCarb
        );

        MacroTotalsDto eatenPercent = buildPercentTotals(eatenCal, eatenPro, eatenFat, eatenCarb, targets);
        MacroTotalsDto plannedPercent = buildPercentTotals(plannedCal, plannedPro, plannedFat, plannedCarb, targets);

        return DailyBalanceResponse.builder()
                .date(targetDate)
                .profileConfigured(profileConfigured)
                .targets(targets)
                .planned(planned)
                .eaten(eaten)
                .remainingToEat(remainingToEat)
                .remainingToPlan(remainingToPlan)
                .eatenPercent(eatenPercent)
                .plannedPercent(plannedPercent)
                .meals(mealResponses)
                .build();
    }

    /*
     * Calculates unrounded calories and macros for a scheduled entry (recipe or standalone ingredient)
     * to avoid cumulative rounding drift across multiple meals in a day.
     */
    private MacroValues computeExactMacros(ScheduledMeal entry) {
        double calories = 0.0;
        double protein = 0.0;
        double fats = 0.0;
        double carbs = 0.0;

        if (entry.getMeal() != null) {
            Meal meal = entry.getMeal();
            int defaultServings = Math.max(1, meal.getDefaultServings());
            double scale = entry.getServings() / defaultServings;

            if (meal.getIngredients() != null) {
                for (MealIngredient mi : meal.getIngredients()) {
                    Ingredient ing = mi.getIngredient();
                    if (ing == null) {
                        continue;
                    }
                    double factor100g = (mi.getWeightG() / 100.0) * scale;
                    calories += safe(ing.getCalories100g()) * factor100g;
                    protein += safe(ing.getProtein100g()) * factor100g;
                    fats += safe(ing.getFats100g()) * factor100g;
                    carbs += safe(ing.getCarbs100g()) * factor100g;
                }
            }
        } else if (entry.getIngredient() != null) {
            Ingredient ing = entry.getIngredient();
            double factor100g = entry.getServings() / 100.0;
            calories = safe(ing.getCalories100g()) * factor100g;
            protein = safe(ing.getProtein100g()) * factor100g;
            fats = safe(ing.getFats100g()) * factor100g;
            carbs = safe(ing.getCarbs100g()) * factor100g;
        }

        return new MacroValues(calories, protein, fats, carbs);
    }

    private MacroTotalsDto buildRoundedTotals(double calories, double protein, double fats, double carbs) {
        return MacroTotalsDto.builder()
                .calories(round1(calories))
                .protein(round1(protein))
                .fats(round1(fats))
                .carbs(round1(carbs))
                .build();
    }

    private MacroTotalsDto buildPercentTotals(
            double calories,
            double protein,
            double fats,
            double carbs,
            MacroTotalsDto targets) {
        return MacroTotalsDto.builder()
                .calories(percentOf(calories, targets.getCalories()))
                .protein(percentOf(protein, targets.getProtein()))
                .fats(percentOf(fats, targets.getFats()))
                .carbs(percentOf(carbs, targets.getCarbs()))
                .build();
    }

    private double percentOf(double actual, double target) {
        if (target <= 0) {
            return 0.0;
        }
        return round1((actual / target) * 100.0);
    }

    private double safe(Double value) {
        return value != null ? value : 0.0;
    }

    private double round1(double value) {
        return Math.round(value * 10.0) / 10.0;
    }

    private record MacroValues(double calories, double protein, double fats, double carbs) {
    }
}