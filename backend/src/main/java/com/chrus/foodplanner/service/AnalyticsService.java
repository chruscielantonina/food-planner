package com.chrus.foodplanner.service;

import com.chrus.foodplanner.dto.*;
import com.chrus.foodplanner.model.*;
import com.chrus.foodplanner.repository.DieteticProfileRepository;
import com.chrus.foodplanner.repository.ScheduledMealRepository;
import com.chrus.foodplanner.util.EntryIngredients;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDate;
import java.time.temporal.ChronoUnit;
import java.util.*;

/**
 * Service responsible for nutritional analytics.
 * It calculates the daily balance of calories and macronutrients, tracks vitamin intake
 * with the detection of deficiencies, and prepares summaries of longer periods.
 * Planned and eaten amounts are always counted separately.
 */
@Service
@RequiredArgsConstructor
public class AnalyticsService {

    /** Maximum number of days that can be analyzed at once. */
    private static final int MAX_ANALYTICS_DAYS = 90;

    /** Length of the period summary when no start date is given. */
    private static final int DEFAULT_PERIOD_DAYS = 7;

    /** Daily calorie target used when the user has no dietetic profile (kcal). */
    private static final double DEFAULT_CALORIES = 2000.0;

    /** Daily protein target used when the user has no dietetic profile (g). */
    private static final double DEFAULT_PROTEIN_G = 120.0;

    /** Daily fat target used when the user has no dietetic profile (g). */
    private static final double DEFAULT_FATS_G = 65.0;

    /** Daily carbohydrate target used when the user has no dietetic profile (g). */
    private static final double DEFAULT_CARBS_G = 230.0;

    /** Default daily target for vitamin A (mcg). */
    private static final double DEFAULT_VITAMIN_A_MCG = 800.0;

    /** Default daily target for vitamin C (mg). */
    private static final double DEFAULT_VITAMIN_C_MG = 80.0;

    /** Default daily target for vitamin D (mcg). */
    private static final double DEFAULT_VITAMIN_D_MCG = 15.0;

    /** Default daily target for vitamin E (mg). */
    private static final double DEFAULT_VITAMIN_E_MG = 10.0;

    /** Default daily target for vitamin B12 (mcg). */
    private static final double DEFAULT_VITAMIN_B12_MCG = 2.4;

    /** Intake below this percentage of the target is treated as a deficiency. */
    private static final double DEFICIENCY_THRESHOLD_PERCENT = 80.0;

    /** Intake above this percentage of the target is classified as high. */
    private static final double HIGH_INTAKE_THRESHOLD_PERCENT = 150.0;

    /** Provides the calendar and diary entries to analyze. */
    private final ScheduledMealRepository scheduledMealRepository;

    /** Provides the nutritional targets of the user. */
    private final DieteticProfileRepository dieteticProfileRepository;

    /** Converts schedule entries to response DTOs. */
    private final ScheduledMealService scheduledMealService;

    /**
     * Computes the daily energy and macronutrient balance for the specified date.
     * Compares planned and eaten entries with the {@link DieteticProfile} targets and calculates the remaining
     * amounts and completion percentages. Entries added directly in the diary count only as eaten.
     *
     * @param date        the target calendar date (defaults to today when null)
     * @param currentUser the currently authenticated user
     * @return a {@link DailyBalanceResponse} with the entries of the day, totals, targets and remaining values
     */
    @Transactional(readOnly = true)
    public DailyBalanceResponse getDailyBalance(LocalDate date, User currentUser) {
        LocalDate targetDate = date != null ? date : LocalDate.now();

        Optional<DieteticProfile> profileOpt = dieteticProfileRepository.findByUserId(currentUser.getId());
        boolean profileConfigured = profileOpt.isPresent() && profileOpt.get().getTargetCalories() > 0;
        MacroTotalsDto targets = resolveMacroTargets(profileOpt);

        List<ScheduledMeal> entries = scheduledMealRepository
                .findByUserIdAndScheduledDateOrderByCreatedAtAsc(currentUser.getId(), targetDate);

        double plannedCal = 0.0, plannedPro = 0.0, plannedFat = 0.0, plannedCarb = 0.0;
        double eatenCal = 0.0, eatenPro = 0.0, eatenFat = 0.0, eatenCarb = 0.0;

        List<ScheduledMealResponse> mealResponses = new ArrayList<>(entries.size());

        for (ScheduledMeal entry : entries) {
            MacroValues values = computeExactMacros(entry);

            if (!entry.isAddedInDiary()) {
                plannedCal += values.calories;
                plannedPro += values.protein;
                plannedFat += values.fats;
                plannedCarb += values.carbs;
            }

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
     * When only one date is given, that single day is analyzed.
     *
     * @param dateFrom    start of the analyzed range (defaults to today when both dates are null)
     * @param dateTo      end of the analyzed range (defaults to {@code dateFrom} when omitted)
     * @param currentUser the currently authenticated user
     * @return a {@link VitaminAnalyticsResponse} detailing each vitamin's intake and detected deficiencies
     * @throws IllegalArgumentException if {@code dateFrom} is after {@code dateTo} or the range exceeds
     *                                  {@value #MAX_ANALYTICS_DAYS} days
     */
    @Transactional(readOnly = true)
    public VitaminAnalyticsResponse getVitaminAnalytics(
            LocalDate dateFrom,
            LocalDate dateTo,
            User currentUser) {
        LocalDate resolvedFrom = dateFrom != null ? dateFrom : (dateTo != null ? dateTo : LocalDate.now());
        LocalDate resolvedTo = dateTo != null ? dateTo : resolvedFrom;
        long totalDays = validateAndCountDays(resolvedFrom, resolvedTo);

        Optional<DieteticProfile> profileOpt = dieteticProfileRepository.findByUserId(currentUser.getId());
        boolean profileConfigured = profileOpt.isPresent() && hasConfiguredVitaminTargets(profileOpt.get());

        List<ScheduledMeal> entries = scheduledMealRepository
                .findByUserIdAndScheduledDateBetweenOrderByScheduledDateAscCreatedAtAsc(
                        currentUser.getId(),
                        resolvedFrom,
                        resolvedTo
                );

        List<VitaminStatusDto> vitamins = computeVitaminStatuses(profileOpt, entries, totalDays);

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

    /**
     * Generates a nutritional summary of a chosen date range, including average daily calories
     * and macronutrients, target realization percentages, vitamin coverage and a day-by-day breakdown for charts.
     * Without a start date it covers {@value #DEFAULT_PERIOD_DAYS} days ending on {@code dateTo} (or today),
     * and when only the start date is given, it covers that single day.
     *
     * @param dateFrom    optional start date of the period (inclusive)
     * @param dateTo      optional end date of the period (inclusive)
     * @param currentUser the currently authenticated user
     * @return a {@link PeriodSummaryResponse} containing aggregated averages, vitamins, and daily points
     * @throws IllegalArgumentException if {@code dateFrom} is after {@code dateTo} or the range exceeds
     *                                  {@value #MAX_ANALYTICS_DAYS} days
     */
    @Transactional(readOnly = true)
    public PeriodSummaryResponse getPeriodSummary(
            LocalDate dateFrom,
            LocalDate dateTo,
            User currentUser) {
        LocalDate resolvedTo;
        LocalDate resolvedFrom;
        if (dateFrom == null && dateTo == null) {
            resolvedTo = LocalDate.now();
            resolvedFrom = resolvedTo.minusDays(DEFAULT_PERIOD_DAYS - 1L);
        } else if (dateFrom != null && dateTo == null) {
            resolvedFrom = dateFrom;
            resolvedTo = dateFrom;
        } else if (dateFrom == null) {
            resolvedTo = dateTo;
            resolvedFrom = resolvedTo.minusDays(DEFAULT_PERIOD_DAYS - 1L);
        } else {
            resolvedFrom = dateFrom;
            resolvedTo = dateTo;
        }

        long totalDays = validateAndCountDays(resolvedFrom, resolvedTo);

        Optional<DieteticProfile> profileOpt = dieteticProfileRepository.findByUserId(currentUser.getId());
        boolean profileConfigured = profileOpt.isPresent() && profileOpt.get().getTargetCalories() > 0;
        MacroTotalsDto dailyTargets = resolveMacroTargets(profileOpt);

        List<ScheduledMeal> entries = scheduledMealRepository
                .findByUserIdAndScheduledDateBetweenOrderByScheduledDateAscCreatedAtAsc(
                        currentUser.getId(),
                        resolvedFrom,
                        resolvedTo
                );

        Map<LocalDate, DayAccumulator> dailyMap = new LinkedHashMap<>();
        for (LocalDate d = resolvedFrom; !d.isAfter(resolvedTo); d = d.plusDays(1)) {
            dailyMap.put(d, new DayAccumulator());
        }

        double totalPlannedCal = 0.0, totalPlannedPro = 0.0, totalPlannedFat = 0.0, totalPlannedCarb = 0.0;
        double totalEatenCal = 0.0, totalEatenPro = 0.0, totalEatenFat = 0.0, totalEatenCarb = 0.0;

        for (ScheduledMeal entry : entries) {
            MacroValues values = computeExactMacros(entry);
            DayAccumulator acc = dailyMap.get(entry.getScheduledDate());

            if (!entry.isAddedInDiary()) {
                totalPlannedCal += values.calories;
                totalPlannedPro += values.protein;
                totalPlannedFat += values.fats;
                totalPlannedCarb += values.carbs;

                if (acc != null) {
                    acc.plannedMealsCount++;
                    acc.plannedCal += values.calories;
                    acc.plannedPro += values.protein;
                    acc.plannedFat += values.fats;
                    acc.plannedCarb += values.carbs;
                }
            }

            if (entry.isEaten()) {
                totalEatenCal += values.calories;
                totalEatenPro += values.protein;
                totalEatenFat += values.fats;
                totalEatenCarb += values.carbs;

                if (acc != null) {
                    acc.eatenMealsCount++;
                    acc.eatenCal += values.calories;
                    acc.eatenPro += values.protein;
                    acc.eatenFat += values.fats;
                    acc.eatenCarb += values.carbs;
                }
            }
        }

        int daysWithPlanned = 0;
        int daysWithEaten = 0;
        List<DailySummaryPointDto> dailyBreakdown = new ArrayList<>((int) totalDays);

        for (Map.Entry<LocalDate, DayAccumulator> mapEntry : dailyMap.entrySet()) {
            DayAccumulator acc = mapEntry.getValue();
            if (acc.plannedMealsCount > 0) {
                daysWithPlanned++;
            }
            if (acc.eatenMealsCount > 0) {
                daysWithEaten++;
            }

            dailyBreakdown.add(DailySummaryPointDto.builder()
                    .date(mapEntry.getKey())
                    .plannedMealsCount(acc.plannedMealsCount)
                    .eatenMealsCount(acc.eatenMealsCount)
                    .planned(buildRoundedTotals(acc.plannedCal, acc.plannedPro, acc.plannedFat, acc.plannedCarb))
                    .eaten(buildRoundedTotals(acc.eatenCal, acc.eatenPro, acc.eatenFat, acc.eatenCarb))
                    .build());
        }

        double avgPlannedCal = totalPlannedCal / totalDays;
        double avgPlannedPro = totalPlannedPro / totalDays;
        double avgPlannedFat = totalPlannedFat / totalDays;
        double avgPlannedCarb = totalPlannedCarb / totalDays;

        double avgEatenCal = totalEatenCal / totalDays;
        double avgEatenPro = totalEatenPro / totalDays;
        double avgEatenFat = totalEatenFat / totalDays;
        double avgEatenCarb = totalEatenCarb / totalDays;

        List<VitaminStatusDto> vitamins = computeVitaminStatuses(profileOpt, entries, totalDays);
        List<String> plannedDeficiencies = vitamins.stream()
                .filter(VitaminStatusDto::isPlannedDeficient)
                .map(VitaminStatusDto::getName)
                .toList();
        List<String> eatenDeficiencies = vitamins.stream()
                .filter(VitaminStatusDto::isEatenDeficient)
                .map(VitaminStatusDto::getName)
                .toList();

        return PeriodSummaryResponse.builder()
                .dateFrom(resolvedFrom)
                .dateTo(resolvedTo)
                .totalDays((int) totalDays)
                .daysWithPlannedMeals(daysWithPlanned)
                .daysWithEatenMeals(daysWithEaten)
                .profileConfigured(profileConfigured)
                .dailyTargets(dailyTargets)
                .plannedTotals(buildRoundedTotals(totalPlannedCal, totalPlannedPro, totalPlannedFat, totalPlannedCarb))
                .eatenTotals(buildRoundedTotals(totalEatenCal, totalEatenPro, totalEatenFat, totalEatenCarb))
                .plannedDailyAverage(buildRoundedTotals(avgPlannedCal, avgPlannedPro, avgPlannedFat, avgPlannedCarb))
                .eatenDailyAverage(buildRoundedTotals(avgEatenCal, avgEatenPro, avgEatenFat, avgEatenCarb))
                .plannedTargetPercent(buildPercentTotals(avgPlannedCal, avgPlannedPro, avgPlannedFat, avgPlannedCarb, dailyTargets))
                .eatenTargetPercent(buildPercentTotals(avgEatenCal, avgEatenPro, avgEatenFat, avgEatenCarb, dailyTargets))
                .vitamins(vitamins)
                .plannedDeficiencies(plannedDeficiencies)
                .eatenDeficiencies(eatenDeficiencies)
                .dailyBreakdown(dailyBreakdown)
                .build();
    }

    /**
     * Checks that the date range is valid and not longer than {@value #MAX_ANALYTICS_DAYS} days.
     *
     * @param from the first day of the range
     * @param to   the last day of the range
     * @return the number of days in the range, including both ends
     */
    private long validateAndCountDays(LocalDate from, LocalDate to) {
        if (from.isAfter(to)) {
            throw new IllegalArgumentException("dateFrom cannot be after dateTo.");
        }
        long totalDays = ChronoUnit.DAYS.between(from, to) + 1;
        if (totalDays > MAX_ANALYTICS_DAYS) {
            throw new IllegalArgumentException("Analytics range cannot exceed " + MAX_ANALYTICS_DAYS + " days.");
        }
        return totalDays;
    }

    /**
     * Resolves daily calorie and macronutrient targets from DieteticProfile, falling back to defaults.
     */
    private MacroTotalsDto resolveMacroTargets(Optional<DieteticProfile> profileOpt) {
        if (profileOpt.isPresent() && profileOpt.get().getTargetCalories() > 0) {
            DieteticProfile p = profileOpt.get();
            return MacroTotalsDto.builder()
                    .calories(p.getTargetCalories())
                    .protein(round1(p.getTargetProteinG()))
                    .fats(round1(p.getTargetFatsG()))
                    .carbs(round1(p.getTargetCarbsG()))
                    .build();
        }
        return MacroTotalsDto.builder()
                .calories(DEFAULT_CALORIES)
                .protein(DEFAULT_PROTEIN_G)
                .fats(DEFAULT_FATS_G)
                .carbs(DEFAULT_CARBS_G)
                .build();
    }

    /**
     * Aggregates vitamin intake across the provided scheduled meals and builds RWS status DTOs.
     */
    private List<VitaminStatusDto> computeVitaminStatuses(
            Optional<DieteticProfile> profileOpt,
            List<ScheduledMeal> entries,
            long totalDays) {
        double targetA = resolveTarget(profileOpt.map(DieteticProfile::getTargetVitaminAMcg).orElse(0.0), DEFAULT_VITAMIN_A_MCG);
        double targetC = resolveTarget(profileOpt.map(DieteticProfile::getTargetVitaminCMg).orElse(0.0), DEFAULT_VITAMIN_C_MG);
        double targetD = resolveTarget(profileOpt.map(DieteticProfile::getTargetVitaminDMcg).orElse(0.0), DEFAULT_VITAMIN_D_MCG);
        double targetE = resolveTarget(profileOpt.map(DieteticProfile::getTargetVitaminEMg).orElse(0.0), DEFAULT_VITAMIN_E_MG);
        double targetB12 = resolveTarget(profileOpt.map(DieteticProfile::getTargetVitaminB12Mcg).orElse(0.0), DEFAULT_VITAMIN_B12_MCG);

        double plannedA = 0.0, plannedC = 0.0, plannedD = 0.0, plannedE = 0.0, plannedB12 = 0.0;
        double eatenA = 0.0, eatenC = 0.0, eatenD = 0.0, eatenE = 0.0, eatenB12 = 0.0;

        for (ScheduledMeal entry : entries) {
            VitaminValues values = computeExactVitamins(entry);

            if (!entry.isAddedInDiary()) {
                plannedA += values.vitA;
                plannedC += values.vitC;
                plannedD += values.vitD;
                plannedE += values.vitE;
                plannedB12 += values.vitB12;
            }

            if (entry.isEaten()) {
                eatenA += values.vitA;
                eatenC += values.vitC;
                eatenD += values.vitD;
                eatenE += values.vitE;
                eatenB12 += values.vitB12;
            }
        }

        return List.of(
                buildVitaminStatus("VITAMIN_A", "Witamina A", "mcg", targetA, plannedA, eatenA, totalDays),
                buildVitaminStatus("VITAMIN_C", "Witamina C", "mg", targetC, plannedC, eatenC, totalDays),
                buildVitaminStatus("VITAMIN_D", "Witamina D", "mcg", targetD, plannedD, eatenD, totalDays),
                buildVitaminStatus("VITAMIN_E", "Witamina E", "mg", targetE, plannedE, eatenE, totalDays),
                buildVitaminStatus("VITAMIN_B12", "Witamina B12", "mcg", targetB12, plannedB12, eatenB12, totalDays)
        );
    }

    /**
     * Builds the status of a single vitamin with cumulative totals, daily averages, RWS realization
     * percentages and deficiency flags.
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

    /**
     * Calculates unrounded vitamin totals for a scheduled entry (recipe or standalone ingredient).
     */
    private VitaminValues computeExactVitamins(ScheduledMeal entry) {
        double vitA = 0.0, vitC = 0.0, vitD = 0.0, vitE = 0.0, vitB12 = 0.0;

        if (entry.getMeal() != null) {
            for (EntryIngredients.Item item : EntryIngredients.forEntry(entry)) {
                Ingredient ing = item.ingredient();
                double factor100g = (item.gramsPerServing() / 100.0) * entry.getServings();
                vitA += safe(ing.getVitaminA100g()) * factor100g;
                vitC += safe(ing.getVitaminC100g()) * factor100g;
                vitD += safe(ing.getVitaminD100g()) * factor100g;
                vitE += safe(ing.getVitaminE100g()) * factor100g;
                vitB12 += safe(ing.getVitaminB12100g()) * factor100g;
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

    /** Checks whether the profile has a target set for at least one vitamin. */
    private boolean hasConfiguredVitaminTargets(DieteticProfile profile) {
        return profile.getTargetVitaminAMcg() > 0
                || profile.getTargetVitaminCMg() > 0
                || profile.getTargetVitaminDMcg() > 0
                || profile.getTargetVitaminEMg() > 0
                || profile.getTargetVitaminB12Mcg() > 0;
    }

    /** Returns the target from the profile, or the default one if it is not set. */
    private double resolveTarget(double profileValue, double defaultValue) {
        return profileValue > 0 ? profileValue : defaultValue;
    }

    /** Classifies intake as DEFICIENT (below 80% of the target), OPTIMAL (80-150%) or HIGH (above 150%). */
    private String classifyRwsStatus(double rwsPercent) {
        if (rwsPercent < DEFICIENCY_THRESHOLD_PERCENT) {
            return "DEFICIENT";
        }
        if (rwsPercent > HIGH_INTAKE_THRESHOLD_PERCENT) {
            return "HIGH";
        }
        return "OPTIMAL";
    }

    /**
     * Calculates unrounded calories and macros for a scheduled entry (recipe or standalone ingredient)
     * to avoid cumulative rounding drift across multiple meals in a day.
     */
    private MacroValues computeExactMacros(ScheduledMeal entry) {
        double calories = 0.0;
        double protein = 0.0;
        double fats = 0.0;
        double carbs = 0.0;

        if (entry.getMeal() != null) {
            for (EntryIngredients.Item item : EntryIngredients.forEntry(entry)) {
                Ingredient ing = item.ingredient();
                double factor100g = (item.gramsPerServing() / 100.0) * entry.getServings();
                calories += safe(ing.getCalories100g()) * factor100g;
                protein += safe(ing.getProtein100g()) * factor100g;
                fats += safe(ing.getFats100g()) * factor100g;
                carbs += safe(ing.getCarbs100g()) * factor100g;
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

    /** Creates a DTO with calories and macronutrients rounded to one decimal place. */
    private MacroTotalsDto buildRoundedTotals(double calories, double protein, double fats, double carbs) {
        return MacroTotalsDto.builder()
                .calories(round1(calories))
                .protein(round1(protein))
                .fats(round1(fats))
                .carbs(round1(carbs))
                .build();
    }

    /** Calculates what percentage of each target has been reached. */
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

    /** Calculates the percentage of the target that has been reached, or 0 if there is no target. */
    private double percentOf(double actual, double target) {
        if (target <= 0) {
            return 0.0;
        }
        return round1((actual / target) * 100.0);
    }

    /** Returns the given value, or 0 when it is null, so missing nutrition data does not break calculations. */
    private double safe(Double value) {
        return value != null ? value : 0.0;
    }

    /** Rounds a value to one decimal place. */
    private double round1(double value) {
        return Math.round(value * 10.0) / 10.0;
    }

    /** Rounds a value to two decimal places. */
    private double round2(double value) {
        return Math.round(value * 100.0) / 100.0;
    }

    /**
     * Unrounded calories and macronutrients of a schedule entry.
     *
     * @param calories energy in kcal
     * @param protein  protein in grams
     * @param fats     fats in grams
     * @param carbs    carbohydrates in grams
     */
    private record MacroValues(double calories, double protein, double fats, double carbs) {
    }

    /**
     * Unrounded vitamin content of a schedule entry.
     *
     * @param vitA   vitamin A in mcg
     * @param vitC   vitamin C in mg
     * @param vitD   vitamin D in mcg
     * @param vitE   vitamin E in mg
     * @param vitB12 vitamin B12 in mcg
     */
    private record VitaminValues(double vitA, double vitC, double vitD, double vitE, double vitB12) {
    }

    /** Collects the totals of a single day while a period summary is being calculated. */
    private static class DayAccumulator {
        /** Number of planned entries. */
        int plannedMealsCount = 0;

        /** Number of eaten entries. */
        int eatenMealsCount = 0;

        /** Calories (kcal) and macronutrients (g) of the planned entries. */
        double plannedCal = 0.0, plannedPro = 0.0, plannedFat = 0.0, plannedCarb = 0.0;

        /** Calories (kcal) and macronutrients (g) of the eaten entries. */
        double eatenCal = 0.0, eatenPro = 0.0, eatenFat = 0.0, eatenCarb = 0.0;
    }
}
