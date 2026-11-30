package com.chrus.foodplanner.service;

import com.chrus.foodplanner.dto.*;
import com.chrus.foodplanner.model.*;
import com.chrus.foodplanner.repository.DieteticProfileRepository;
import com.chrus.foodplanner.repository.ScheduledMealRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDate;
import java.time.temporal.ChronoUnit;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

/**
 * Service responsible for nutritional analytics, including daily caloric and macronutrient
 * balance monitoring (UC-6.1) and vitamin intake / RWS deficiency tracking (UC-6.2).
 */
@Service
@RequiredArgsConstructor
public class AnalyticsService {

    private static final int MAX_ANALYTICS_DAYS = 90;

    private static final double DEFAULT_CALORIES = 2000.0;
    private static final double DEFAULT_PROTEIN_G = 120.0;
    private static final double DEFAULT_FATS_G = 65.0;
    private static final double DEFAULT_CARBS_G = 230.0;

    private static final double DEFAULT_VITAMIN_A_MCG = 800.0;
    private static final double DEFAULT_VITAMIN_C_MG = 80.0;
    private static final double DEFAULT_VITAMIN_D_MCG = 15.0;
    private static final double DEFAULT_VITAMIN_E_MG = 15.0;
    private static final double DEFAULT_VITAMIN_B12_MCG = 2.4;

    private static final double DEFICIENCY_THRESHOLD_PERCENT = 80.0;
    private static final double HIGH_INTAKE_THRESHOLD_PERCENT = 150.0;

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

    /**
     * Computes cumulative vitamin intake (A, C, D, E, B12), daily averages, RWS realization
     * percentages, and deficiency flags across a single day or date range.
     *
     * @param dateFrom    start of the analyzed range (defaults to today when both dates are null)
     * @param dateTo      end of the analyzed range (defaults to {@code dateFrom} when omitted)
     * @param currentUser the currently authenticated user
     * @return a {@link VitaminAnalyticsResponse} detailing each vitamin's intake and detected deficiencies
     * @throws IllegalArgumentException if {@code dateFrom} is after {@code dateTo} or range exceeds {@value #MAX_ANALYTICS_DAYS} days
     */
    @Transactional(readOnly = true)
    public VitaminAnalyticsResponse getVitaminAnalytics(
            LocalDate dateFrom,
            LocalDate dateTo,
            User currentUser) {
        LocalDate resolvedFrom = dateFrom != null ? dateFrom : (dateTo != null ? dateTo : LocalDate.now());
        LocalDate resolvedTo = dateTo != null ? dateTo : resolvedFrom;

        if (resolvedFrom.isAfter(resolvedTo)) {
            throw new IllegalArgumentException("dateFrom cannot be after dateTo.");
        }

        long totalDays = ChronoUnit.DAYS.between(resolvedFrom, resolvedTo) + 1;
        if (totalDays > MAX_ANALYTICS_DAYS) {
            throw new IllegalArgumentException("Analytics range cannot exceed " + MAX_ANALYTICS_DAYS + " days.");
        }

        Optional<DieteticProfile> profileOpt = dieteticProfileRepository.findByUserId(currentUser.getId());
        boolean profileConfigured = profileOpt.isPresent() && hasConfiguredVitaminTargets(profileOpt.get());

        double targetA = resolveTarget(profileOpt.map(DieteticProfile::getTargetVitaminAMcg).orElse(0.0), DEFAULT_VITAMIN_A_MCG);
        double targetC = resolveTarget(profileOpt.map(DieteticProfile::getTargetVitaminCMg).orElse(0.0), DEFAULT_VITAMIN_C_MG);
        double targetD = resolveTarget(profileOpt.map(DieteticProfile::getTargetVitaminDMcg).orElse(0.0), DEFAULT_VITAMIN_D_MCG);
        double targetE = resolveTarget(profileOpt.map(DieteticProfile::getTargetVitaminEMg).orElse(0.0), DEFAULT_VITAMIN_E_MG);
        double targetB12 = resolveTarget(profileOpt.map(DieteticProfile::getTargetVitaminB12Mcg).orElse(0.0), DEFAULT_VITAMIN_B12_MCG);

        List<ScheduledMeal> entries = scheduledMealRepository
                .findByUserIdAndScheduledDateBetweenOrderByScheduledDateAscCreatedAtAsc(
                        currentUser.getId(),
                        resolvedFrom,
                        resolvedTo
                );

        double plannedA = 0.0, plannedC = 0.0, plannedD = 0.0, plannedE = 0.0, plannedB12 = 0.0;
        double eatenA = 0.0, eatenC = 0.0, eatenD = 0.0, eatenE = 0.0, eatenB12 = 0.0;

        for (ScheduledMeal entry : entries) {
            VitaminValues values = computeExactVitamins(entry);

            plannedA += values.vitA;
            plannedC += values.vitC;
            plannedD += values.vitD;
            plannedE += values.vitE;
            plannedB12 += values.vitB12;

            if (entry.isEaten()) {
                eatenA += values.vitA;
                eatenC += values.vitC;
                eatenD += values.vitD;
                eatenE += values.vitE;
                eatenB12 += values.vitB12;
            }
        }

        List<VitaminStatusDto> vitamins = List.of(
                buildVitaminStatus("VITAMIN_A", "Witamina A", "mcg", targetA, plannedA, eatenA, totalDays),
                buildVitaminStatus("VITAMIN_C", "Witamina C", "mg", targetC, plannedC, eatenC, totalDays),
                buildVitaminStatus("VITAMIN_D", "Witamina D", "mcg", targetD, plannedD, eatenD, totalDays),
                buildVitaminStatus("VITAMIN_E", "Witamina E", "mg", targetE, plannedE, eatenE, totalDays),
                buildVitaminStatus("VITAMIN_B12", "Witamina B12", "mcg", targetB12, plannedB12, eatenB12, totalDays)
        );

        List<String> eatenDeficiencies = vitamins.stream()
                .filter(VitaminStatusDto::isEatenDeficient)
                .map(VitaminStatusDto::getName)
                .toList();

        List<String> plannedDeficiencies = vitamins.stream()
                .filter(VitaminStatusDto::isPlannedDeficient)
                .map(VitaminStatusDto::getName)
                .toList();

        return VitaminAnalyticsResponse.builder()
                .dateFrom(resolvedFrom)
                .dateTo(resolvedTo)
                .totalDays((int) totalDays)
                .profileConfigured(profileConfigured)
                .deficiencyThresholdPercent(DEFICIENCY_THRESHOLD_PERCENT)
                .vitamins(vitamins)
                .eatenDeficiencies(eatenDeficiencies)
                .plannedDeficiencies(plannedDeficiencies)
                .build();
    }

    /*
     * Builds a single VitaminStatusDto with cumulative totals, daily averages, RWS realization
     * percentages, and deficiency classification (< 80% DEFICIENT, 80-150% OPTIMAL, > 150% HIGH).
     */
    private VitaminStatusDto buildVitaminStatus(
            String code,
            String name,
            String unit,
            double dailyTarget,
            double plannedTotal,
            double eatenTotal,
            long totalDays) {

        double periodTarget = dailyTarget * totalDays;
        double plannedDailyAvg = plannedTotal / totalDays;
        double eatenDailyAvg = eatenTotal / totalDays;

        double plannedRwsPercent = percentOf(plannedTotal, periodTarget);
        double eatenRwsPercent = percentOf(eatenTotal, periodTarget);

        boolean plannedDeficient = plannedRwsPercent < DEFICIENCY_THRESHOLD_PERCENT;
        boolean eatenDeficient = eatenRwsPercent < DEFICIENCY_THRESHOLD_PERCENT;

        return VitaminStatusDto.builder()
                .code(code)
                .name(name)
                .unit(unit)
                .dailyTarget(round2(dailyTarget))
                .periodTarget(round2(periodTarget))
                .plannedTotal(round2(plannedTotal))
                .eatenTotal(round2(eatenTotal))
                .plannedDailyAverage(round2(plannedDailyAvg))
                .eatenDailyAverage(round2(eatenDailyAvg))
                .plannedRwsPercent(plannedRwsPercent)
                .eatenRwsPercent(eatenRwsPercent)
                .plannedDeficient(plannedDeficient)
                .eatenDeficient(eatenDeficient)
                .plannedStatus(classifyRwsStatus(plannedRwsPercent))
                .eatenStatus(classifyRwsStatus(eatenRwsPercent))
                .build();
    }

    /*
     * Calculates unrounded vitamin totals for a scheduled entry (recipe or standalone ingredient).
     */
    private VitaminValues computeExactVitamins(ScheduledMeal entry) {
        double vitA = 0.0, vitC = 0.0, vitD = 0.0, vitE = 0.0, vitB12 = 0.0;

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
                    vitA += safe(ing.getVitaminA100g()) * factor100g;
                    vitC += safe(ing.getVitaminC100g()) * factor100g;
                    vitD += safe(ing.getVitaminD100g()) * factor100g;
                    vitE += safe(ing.getVitaminE100g()) * factor100g;
                    vitB12 += safe(ing.getVitaminB12100g()) * factor100g;
                }
            }
        } else if (entry.getIngredient() != null) {
            Ingredient ing = entry.getIngredient();
            double factor100g = entry.getServings() / 100.0;
            vitA = safe(ing.getVitaminA100g()) * factor100g;
            vitC = safe(ing.getVitaminC100g()) * factor100g;
            vitD = safe(ing.getVitaminD100g()) * factor100g;
            vitE = safe(ing.getVitaminE100g()) * factor100g;
            vitB12 = safe(ing.getVitaminB12100g()) * factor100g;
        }

        return new VitaminValues(vitA, vitC, vitD, vitE, vitB12);
    }

    private boolean hasConfiguredVitaminTargets(DieteticProfile profile) {
        return profile.getTargetVitaminAMcg() > 0
                || profile.getTargetVitaminCMg() > 0
                || profile.getTargetVitaminDMcg() > 0
                || profile.getTargetVitaminEMg() > 0
                || profile.getTargetVitaminB12Mcg() > 0;
    }

    private double resolveTarget(double profileValue, double defaultValue) {
        return profileValue > 0 ? profileValue : defaultValue;
    }

    private String classifyRwsStatus(double rwsPercent) {
        if (rwsPercent < DEFICIENCY_THRESHOLD_PERCENT) {
            return "DEFICIENT";
        }
        if (rwsPercent > HIGH_INTAKE_THRESHOLD_PERCENT) {
            return "HIGH";
        }
        return "OPTIMAL";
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

    private double round2(double value) {
        return Math.round(value * 100.0) / 100.0;
    }

    private record MacroValues(double calories, double protein, double fats, double carbs) {
    }

    private record VitaminValues(double vitA, double vitC, double vitD, double vitE, double vitB12) {
    }
}