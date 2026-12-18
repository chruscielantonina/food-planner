package com.chrus.foodplanner.service;

import com.chrus.foodplanner.dto.*;
import com.chrus.foodplanner.exception.ResourceNotFoundException;
import com.chrus.foodplanner.model.*;
import com.chrus.foodplanner.model.enums.DieteticGoalEnum;
import com.chrus.foodplanner.model.enums.MealSourceEnum;
import com.chrus.foodplanner.model.enums.MealTypeEnum;
import com.chrus.foodplanner.repository.*;
import com.chrus.foodplanner.util.EntryIngredients;
import com.chrus.foodplanner.util.UnitConverter;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDate;
import java.time.temporal.ChronoUnit;
import java.util.*;
import java.util.stream.Collectors;

/**
 * Service responsible for generating automatic meal plan previews, persisting approved plans
 * to the user's schedule, and recommending single meals or replacements tailored to remaining
 * daily calories, Zero Waste pantry stock, dietary constraints, and goal-aware portion scaling.
 */
@Service
@RequiredArgsConstructor
public class RecommendationService {

    private static final int MAX_PLAN_DAYS = 31;
    private static final int TOP_K_PER_SLOT = 6;
    private static final int RECENCY_LOOKBACK_DAYS = 7;
    private static final double RECENCY_FULL_RECOVERY_DAYS = 7.0;
    private static final long EXPIRING_SOON_DAYS = 3;
    private static final long EXPIRING_WEEK_DAYS = 7;

    private static final double MIN_AUTO_SERVINGS = 0.5;
    private static final double MAX_AUTO_SERVINGS = 2.5;

    private static final double MAX_CALORIE_SCORE = 30.0;
    private static final double MAX_MACRO_SCORE = 20.0;
    private static final double MAX_PANTRY_COVERAGE_SCORE = 15.0;
    private static final double MAX_PANTRY_URGENCY_SCORE = 15.0;
    private static final double MAX_RECENCY_SCORE = 20.0;

    // Day-level macro balance: penalty points per 100% relative deviation of the day's total from its target.
    // Excess fat is penalised the most; extra protein the least, because it is the least harmful deviation.
    private static final double DAY_MACRO_PENALTY_WEIGHT = 60.0;
    private static final double FAT_EXCESS_WEIGHT = 1.0;
    private static final double FAT_DEFICIT_WEIGHT = 0.5;
    private static final double PROTEIN_EXCESS_WEIGHT = 0.25;
    private static final double PROTEIN_DEFICIT_WEIGHT = 0.5;
    private static final double CARBS_DEVIATION_WEIGHT = 0.5;

    // Goal-aware calorie window: when losing weight the day may go only slightly over the target,
    // when gaining weight only slightly under it. Maintenance keeps the symmetric tolerance.
    private static final double GOAL_OPPOSITE_SIDE_TOLERANCE = 0.03;
    private static final double CALORIE_PENALTY_WEIGHT = 50.0;
    private static final double CALORIE_PENALTY_AGAINST_GOAL_WEIGHT = 100.0;

    // Share of the needed amount that counts as "enough"; absorbs rounding of scaled servings
    private static final double FULL_COVERAGE_RATIO = 0.999;

    private static final List<MealTypeEnum> DEFAULT_MEAL_TYPES = List.of(
            MealTypeEnum.BREAKFAST,
            MealTypeEnum.LUNCH,
            MealTypeEnum.DINNER
    );

    private static final Map<MealTypeEnum, Double> DEFAULT_SLOT_WEIGHTS = Map.of(
            MealTypeEnum.BREAKFAST, 0.25,
            MealTypeEnum.SECOND_BREAKFAST, 0.10,
            MealTypeEnum.LUNCH, 0.35,
            MealTypeEnum.SNACK, 0.10,
            MealTypeEnum.DINNER, 0.20
    );

    private static final Map<MealTypeEnum, Set<String>> MEAL_TYPE_TAG_ALIASES = Map.of(
            MealTypeEnum.BREAKFAST, Set.of("breakfast", "śniadanie", "sniadanie"),
            MealTypeEnum.SECOND_BREAKFAST, Set.of("second_breakfast", "second breakfast", "drugie śniadanie", "drugie sniadanie"),
            MealTypeEnum.LUNCH, Set.of("lunch", "obiad"),
            MealTypeEnum.SNACK, Set.of("snack", "przekąska", "przekaska", "podwieczorek"),
            MealTypeEnum.DINNER, Set.of("dinner", "kolacja")
    );

    private final MealRepository mealRepository;
    private final DieteticProfileRepository dieteticProfileRepository;
    private final UserExclusionRepository userExclusionRepository;
    private final UserFavoriteMealRepository userFavoriteMealRepository;
    private final PantryRepository pantryRepository;
    private final PantryItemRepository pantryItemRepository;
    private final ScheduledMealRepository scheduledMealRepository;

    @Transactional(readOnly = true)
    public GeneratedPlanResponse generatePlanPreview(MealPlanGenerateRequest request, User currentUser) {
        LocalDate dateFrom = request.getDateFrom();
        LocalDate dateTo = request.getDateTo();

        if (dateFrom.isAfter(dateTo)) {
            throw new IllegalArgumentException("dateFrom cannot be after dateTo.");
        }

        long totalDays = ChronoUnit.DAYS.between(dateFrom, dateTo) + 1;
        if (totalDays > MAX_PLAN_DAYS) {
            throw new IllegalArgumentException("Plan generation range cannot exceed " + MAX_PLAN_DAYS + " days.");
        }

        List<String> warnings = new ArrayList<>();

        // Step 1: Hard filtering by meal source, excluded ingredients, and excluded tags
        List<Meal> availableMeals = mealRepository.findAllAvailableForUser(currentUser);
        if (availableMeals.isEmpty()) {
            throw new IllegalArgumentException("No available meals found to generate a plan.");
        }

        List<Meal> sourcedMeals = filterByMealSource(availableMeals, request.getMealSource(), currentUser);
        if (sourcedMeals.isEmpty()) {
            throw new IllegalArgumentException("No meals found for the selected meal source.");
        }

        List<Meal> eligibleMeals = filterExcludedMeals(sourcedMeals, currentUser);
        if (eligibleMeals.isEmpty()) {
            throw new IllegalArgumentException("No eligible meals remain after applying user exclusions.");
        }

        // Step 2: Load daily targets, goal, and meal slots from DieteticProfile
        Optional<DieteticProfile> profileOpt = dieteticProfileRepository.findByUserId(currentUser.getId());
        DieteticGoalEnum dieteticGoal = resolveDieteticGoal(profileOpt);
        List<MealTypeEnum> targetSlots = resolveMealTypes(request.getMealTypes(), profileOpt);
        MacroSummary dailyTargets = resolveDailyTargets(profileOpt, warnings);
        Map<MealTypeEnum, MacroSummary> slotTargets = distributeTargetsAcrossSlots(dailyTargets, targetSlots);

        boolean autoScaleServings = !Boolean.FALSE.equals(request.getAutoScaleServings());
        double fixedServingsPerMeal = request.getServingsPerMeal() != null ? request.getServingsPerMeal() : 1.0;
        boolean prioritizePantry = !Boolean.FALSE.equals(request.getPrioritizePantry());
        double calorieTolerance = (request.getCalorieTolerancePercent() != null
                ? request.getCalorieTolerancePercent()
                : 5) / 100.0;

        // Precompute single-serving base macros, effective leading ingredient, and allowed meal types from tags
        Map<UUID, MacroSummary> baseMacrosByMealId = new HashMap<>();
        Map<UUID, Ingredient> leadingByMealId = new HashMap<>();
        Map<UUID, Set<MealTypeEnum>> allowedSlotsByMealId = new HashMap<>();
        for (Meal meal : eligibleMeals) {
            baseMacrosByMealId.put(meal.getId(), calculateScaledMacros(meal, 1.0));
            leadingByMealId.put(meal.getId(), resolveEffectiveLeadingIngredient(meal));
            allowedSlotsByMealId.put(meal.getId(), resolveAllowedMealTypesFromTags(meal));
        }

        // Build per-slot candidate pools based on meal-type tags (with safe fallback)
        Map<MealTypeEnum, List<Meal>> eligibleMealsBySlot = buildEligibleMealsBySlot(
                eligibleMeals,
                allowedSlotsByMealId,
                targetSlots,
                warnings
        );

        // Skip meals the user has already seen for this day (single-day regeneration), per slot
        applyRequestedExclusions(eligibleMealsBySlot, request.getExcludeMealIds(), warnings);

        // Load non-expired pantry snapshot (working copy updated across simulated days)
        Map<UUID, PantryStockInfo> simulatedPantry = prioritizePantry
                ? loadActivePantryStock(currentUser)
                : new HashMap<>();

        // Load recent schedule history (past 7 days) so meals eaten recently start with lower recency scores
        Map<UUID, LocalDate> lastScheduledByMealId = loadRecentMealHistory(currentUser, dateFrom);
        // Meals from other days of the unsaved preview also count as recently used
        mergePreviewContext(lastScheduledByMealId, request.getContextMeals(), dateFrom);

        List<GeneratedDayPlanResponse> generatedDays = new ArrayList<>();

        // Step 6: Build days sequentially, updating recency history and simulated pantry stock after each day
        for (LocalDate currentDate = dateFrom; !currentDate.isAfter(dateTo); currentDate = currentDate.plusDays(1)) {
            // Steps 3 & 4: Scale servings per slot, score eligible meals, and keep Top-K
            List<List<ScoredCandidate>> topKPerSlot = new ArrayList<>();
            for (MealTypeEnum slotType : targetSlots) {
                MacroSummary slotTarget = slotTargets.get(slotType);
                List<Meal> slotPool = eligibleMealsBySlot.get(slotType);
                List<ScoredCandidate> scoredForSlot = new ArrayList<>();

                for (Meal meal : slotPool) {
                    MacroSummary baseMacros = baseMacrosByMealId.get(meal.getId());
                    double resolvedServings = resolveServingsForSlot(
                            baseMacros,
                            slotTarget.calories(),
                            dieteticGoal,
                            autoScaleServings,
                            fixedServingsPerMeal
                    );
                    MacroSummary scaledMacros = scaleMacros(baseMacros, resolvedServings);

                    ScoredCandidate candidate = scoreCandidate(
                            meal,
                            slotType,
                            resolvedServings,
                            scaledMacros,
                            leadingByMealId.get(meal.getId()),
                            slotTarget,
                            simulatedPantry,
                            prioritizePantry,
                            lastScheduledByMealId,
                            currentDate
                    );
                    scoredForSlot.add(candidate);
                }

                scoredForSlot.sort(Comparator.comparingDouble(ScoredCandidate::totalScore).reversed());
                int limit = Math.min(TOP_K_PER_SLOT, scoredForSlot.size());
                topKPerSlot.add(new ArrayList<>(scoredForSlot.subList(0, limit)));
            }

            // Step 5: Search combinations of Top-K candidates to find the optimal valid day
            DaySelectionResult dayResult = findBestDayCombination(
                    topKPerSlot,
                    dailyTargets,
                    dieteticGoal,
                    calorieTolerance,
                    simulatedPantry,
                    currentDate,
                    warnings
            );

            List<GeneratedMealSlotResponse> slotResponses = new ArrayList<>();
            double dayCalories = 0.0;
            double dayProtein = 0.0;
            double dayFats = 0.0;
            double dayCarbs = 0.0;

            for (ScoredCandidate chosen : dayResult.chosenCandidates()) {
                Meal meal = chosen.meal();
                MacroSummary m = chosen.macros();

                dayCalories += m.calories();
                dayProtein += m.protein();
                dayFats += m.fats();
                dayCarbs += m.carbs();

                // Update recency map and simulated pantry stock using the actual scaled servings
                lastScheduledByMealId.put(meal.getId(), currentDate);
                if (prioritizePantry && !simulatedPantry.isEmpty()) {
                    consumeSimulatedPantry(chosen, simulatedPantry);
                }

                slotResponses.add(mapToSlotResponse(chosen));
            }

            generatedDays.add(GeneratedDayPlanResponse.builder()
                    .date(currentDate)
                    .targetCalories(round1(dailyTargets.calories()))
                    .totalCalories(round1(dayCalories))
                    .totalProtein(round1(dayProtein))
                    .totalFats(round1(dayFats))
                    .totalCarbs(round1(dayCarbs))
                    .dayScore(round1(dayResult.totalScore()))
                    .meals(slotResponses)
                    .build());
        }

        return GeneratedPlanResponse.builder()
                .dateFrom(dateFrom)
                .dateTo(dateTo)
                .totalDays((int) totalDays)
                .days(generatedDays)
                .warnings(warnings)
                .build();
    }

    @Transactional
    public ApplyMealPlanResponse applyGeneratedPlan(ApplyMealPlanRequest request, User currentUser) {
        List<ApplyMealPlanRequest.PlannedMealItem> items = request.getItems();
        boolean overwriteExisting = Boolean.TRUE.equals(request.getOverwriteExisting());

        Map<UUID, Meal> availableMealsById = mealRepository.findAllAvailableForUser(currentUser)
                .stream()
                .collect(Collectors.toMap(Meal::getId, m -> m, (a, b) -> a));

        LocalDate minDate = items.stream()
                .map(ApplyMealPlanRequest.PlannedMealItem::getDate)
                .min(LocalDate::compareTo)
                .orElseThrow(() -> new IllegalArgumentException("Plan items cannot be empty."));
        LocalDate maxDate = items.stream()
                .map(ApplyMealPlanRequest.PlannedMealItem::getDate)
                .max(LocalDate::compareTo)
                .orElse(minDate);

        List<ScheduledMeal> existingEntries = scheduledMealRepository
                .findByUserIdAndScheduledDateBetweenOrderByScheduledDateAscCreatedAtAsc(
                        currentUser.getId(),
                        minDate,
                        maxDate
                );

        Map<SlotKey, List<ScheduledMeal>> existingBySlot = new HashMap<>();
        for (ScheduledMeal entry : existingEntries) {
            // Diary-only entries are not part of the plan: they neither block nor get replaced
            if (entry.isAddedInDiary()) {
                continue;
            }
            SlotKey key = new SlotKey(entry.getScheduledDate(), entry.getMealType());
            existingBySlot.computeIfAbsent(key, k -> new ArrayList<>()).add(entry);
        }

        List<ScheduledMeal> entriesToDelete = new ArrayList<>();
        List<ScheduledMeal> entriesToSave = new ArrayList<>();
        Set<SlotKey> clearedSlots = new HashSet<>();
        int replacedCount = 0;
        int skippedCount = 0;

        for (ApplyMealPlanRequest.PlannedMealItem item : items) {
            Meal meal = availableMealsById.get(item.getMealId());
            if (meal == null) {
                throw new ResourceNotFoundException("Meal not found or not accessible: " + item.getMealId());
            }

            SlotKey key = new SlotKey(item.getDate(), item.getMealType());
            List<ScheduledMeal> existingInSlot = existingBySlot.get(key);

            if (existingInSlot != null && !existingInSlot.isEmpty()) {
                if (!overwriteExisting) {
                    skippedCount++;
                    continue;
                }
                if (clearedSlots.add(key)) {
                    entriesToDelete.addAll(existingInSlot);
                    replacedCount += existingInSlot.size();
                }
            }

            ScheduledMeal scheduledMeal = new ScheduledMeal();
            scheduledMeal.setUser(currentUser);
            scheduledMeal.setMeal(meal);
            scheduledMeal.setScheduledDate(item.getDate());
            scheduledMeal.setScheduledTime(item.getScheduledTime());
            scheduledMeal.setMealType(item.getMealType());
            scheduledMeal.setServings(item.getServings() != null ? item.getServings() : 1.0);
            entriesToSave.add(scheduledMeal);
        }

        if (!entriesToDelete.isEmpty()) {
            scheduledMealRepository.deleteAll(entriesToDelete);
            scheduledMealRepository.flush();
        }

        List<ScheduledMeal> saved = scheduledMealRepository.saveAll(entriesToSave);

        List<ApplyMealPlanResponse.AppliedMealEntry> savedEntries = saved.stream()
                .map(entry -> ApplyMealPlanResponse.AppliedMealEntry.builder()
                        .scheduledMealId(entry.getId())
                        .date(entry.getScheduledDate())
                        .scheduledTime(entry.getScheduledTime())
                        .mealType(entry.getMealType())
                        .mealId(entry.getMeal().getId())
                        .mealName(entry.getMeal().getName())
                        .mealNameEn(entry.getMeal().getNameEn())
                        .servings(entry.getServings())
                        .build())
                .collect(Collectors.toList());

        return ApplyMealPlanResponse.builder()
                .savedCount(savedEntries.size())
                .replacedCount(replacedCount)
                .skippedCount(skippedCount)
                .savedEntries(savedEntries)
                .build();
    }

    @Transactional(readOnly = true)
    public SingleMealRecommendationResponse recommendSingleMeal(
            SingleMealRecommendationRequest request,
            User currentUser) {
        LocalDate date = request.getDate();
        MealTypeEnum slotType = request.getMealType();
        boolean autoScaleServings = !Boolean.FALSE.equals(request.getAutoScaleServings());
        double fixedServings = request.getServings() != null ? request.getServings() : 1.0;
        boolean prioritizePantry = !Boolean.FALSE.equals(request.getPrioritizePantry());
        int limit = request.getLimit() != null ? request.getLimit() : 5;

        List<String> warnings = new ArrayList<>();

        // Validate optional replaced entry and collect meals/leading ingredients already scheduled today
        Set<UUID> excludedMealIds = new HashSet<>();
        if (request.getExcludeMealIds() != null) {
            request.getExcludeMealIds().stream()
                    .filter(Objects::nonNull)
                    .forEach(excludedMealIds::add);
        }

        UUID replaceId = request.getReplaceScheduledMealId();
        if (replaceId != null) {
            ScheduledMeal toReplace = scheduledMealRepository.findById(replaceId)
                    .filter(sm -> sm.getUser().getId().equals(currentUser.getId()))
                    .orElseThrow(() -> new ResourceNotFoundException("Scheduled meal not found: " + replaceId));
            if (toReplace.getMeal() != null) {
                excludedMealIds.add(toReplace.getMeal().getId());
            }
        }

        // Step 1: Hard filtering by meal source and user exclusions
        List<Meal> availableMeals = mealRepository.findAllAvailableForUser(currentUser);
        if (availableMeals.isEmpty()) {
            throw new IllegalArgumentException("No available meals found to recommend.");
        }

        List<Meal> sourcedMeals = filterByMealSource(availableMeals, request.getMealSource(), currentUser);
        if (sourcedMeals.isEmpty()) {
            throw new IllegalArgumentException("No meals found for the selected meal source.");
        }

        List<Meal> eligibleMeals = filterExcludedMeals(sourcedMeals, currentUser);
        if (eligibleMeals.isEmpty()) {
            throw new IllegalArgumentException("No eligible meals remain after applying user exclusions.");
        }

        // Load daily targets, goal, and existing schedule for the target date
        Optional<DieteticProfile> profileOpt = dieteticProfileRepository.findByUserId(currentUser.getId());
        DieteticGoalEnum dieteticGoal = resolveDieteticGoal(profileOpt);
        MacroSummary dailyTargets = resolveDailyTargets(profileOpt, warnings);
        List<MealTypeEnum> preferredSlots = resolveMealTypes(null, profileOpt);

        List<ScheduledMeal> dayEntries = scheduledMealRepository
                .findByUserIdAndScheduledDateBetweenOrderByScheduledDateAscCreatedAtAsc(
                        currentUser.getId(),
                        date,
                        date
                );

        double alreadyCalories = 0.0;
        double alreadyProtein = 0.0;
        double alreadyFats = 0.0;
        double alreadyCarbs = 0.0;

        Set<UUID> usedMealIdsToday = new HashSet<>();
        Set<UUID> usedLeadingIdsToday = new HashSet<>();
        Set<MealTypeEnum> filledSlotsToday = EnumSet.noneOf(MealTypeEnum.class);

        for (ScheduledMeal entry : dayEntries) {
            if (replaceId != null && entry.getId().equals(replaceId)) {
                continue;
            }
            MacroSummary entryMacros = calculateScheduledEntryMacros(entry);
            alreadyCalories += entryMacros.calories();
            alreadyProtein += entryMacros.protein();
            alreadyFats += entryMacros.fats();
            alreadyCarbs += entryMacros.carbs();
            filledSlotsToday.add(entry.getMealType());

            if (entry.getMeal() != null) {
                usedMealIdsToday.add(entry.getMeal().getId());
                Ingredient leading = resolveEffectiveLeadingIngredient(entry.getMeal());
                if (leading != null) {
                    usedLeadingIdsToday.add(leading.getId());
                }
            } else if (entry.getIngredient() != null) {
                usedLeadingIdsToday.add(entry.getIngredient().getId());
            }
        }

        MacroSummary remainingDaily = new MacroSummary(
                Math.max(0.0, dailyTargets.calories() - alreadyCalories),
                Math.max(0.0, dailyTargets.protein() - alreadyProtein),
                Math.max(0.0, dailyTargets.fats() - alreadyFats),
                Math.max(0.0, dailyTargets.carbs() - alreadyCarbs)
        );

        MacroSummary slotTarget = computeDynamicSlotTarget(
                slotType,
                dailyTargets,
                remainingDaily,
                preferredSlots,
                filledSlotsToday,
                request.getTargetCaloriesOverride()
        );

        // Filter candidates by slot tags, exclusions/duplicates today, and distinct leading ingredient
        Map<UUID, Ingredient> leadingByMealId = new HashMap<>();
        Map<UUID, Set<MealTypeEnum>> allowedSlotsByMealId = new HashMap<>();
        for (Meal meal : eligibleMeals) {
            leadingByMealId.put(meal.getId(), resolveEffectiveLeadingIngredient(meal));
            allowedSlotsByMealId.put(meal.getId(), resolveAllowedMealTypesFromTags(meal));
        }

        List<Meal> slotTaggedPool = eligibleMeals.stream()
                .filter(meal -> {
                    Set<MealTypeEnum> allowed = allowedSlotsByMealId.get(meal.getId());
                    return allowed == null || allowed.isEmpty() || allowed.contains(slotType);
                })
                .collect(Collectors.toList());

        if (slotTaggedPool.isEmpty()) {
            warnings.add("No meals matched tags for slot " + slotType + "; falling back to all eligible meals.");
            slotTaggedPool = eligibleMeals;
        }

        List<Meal> withoutExcluded = slotTaggedPool.stream()
                .filter(meal -> !excludedMealIds.contains(meal.getId()))
                .filter(meal -> !usedMealIdsToday.contains(meal.getId()))
                .collect(Collectors.toList());

        List<Meal> candidatePool;
        if (!withoutExcluded.isEmpty()) {
            List<Meal> distinctLeading = withoutExcluded.stream()
                    .filter(meal -> {
                        Ingredient leading = leadingByMealId.get(meal.getId());
                        return leading == null || !usedLeadingIdsToday.contains(leading.getId());
                    })
                    .collect(Collectors.toList());

            if (!distinctLeading.isEmpty()) {
                candidatePool = distinctLeading;
            } else {
                warnings.add("All alternative meals share a leading ingredient with meals already scheduled today.");
                candidatePool = withoutExcluded;
            }
        } else {
            warnings.add("No unused alternative meals available for slot " + slotType + "; showing all slot-matching meals.");
            candidatePool = slotTaggedPool;
        }

        Map<UUID, PantryStockInfo> activePantry = prioritizePantry
                ? loadActivePantryStock(currentUser)
                : new HashMap<>();
        Map<UUID, LocalDate> recentHistory = loadRecentMealHistory(currentUser, date);

        List<ScoredCandidate> scored = new ArrayList<>();
        for (Meal meal : candidatePool) {
            MacroSummary baseMacros = calculateScaledMacros(meal, 1.0);
            double resolvedServings = resolveServingsForSlot(
                    baseMacros,
                    slotTarget.calories(),
                    dieteticGoal,
                    autoScaleServings,
                    fixedServings
            );
            MacroSummary mealMacros = scaleMacros(baseMacros, resolvedServings);

            scored.add(scoreCandidate(
                    meal,
                    slotType,
                    resolvedServings,
                    mealMacros,
                    leadingByMealId.get(meal.getId()),
                    slotTarget,
                    activePantry,
                    prioritizePantry,
                    recentHistory,
                    date
            ));
        }

        scored.sort(Comparator.comparingDouble(ScoredCandidate::totalScore).reversed());

        List<GeneratedMealSlotResponse> recommendations = scored.stream()
                .limit(limit)
                .map(this::mapToSlotResponse)
                .collect(Collectors.toList());

        return SingleMealRecommendationResponse.builder()
                .date(date)
                .mealType(slotType)
                .dailyTargetCalories(round1(dailyTargets.calories()))
                .alreadyScheduledCalories(round1(alreadyCalories))
                .remainingDailyCalories(round1(dailyTargets.calories() - alreadyCalories))
                .slotTargetCalories(round1(slotTarget.calories()))
                .recommendations(recommendations)
                .warnings(warnings)
                .build();
    }

    private List<Meal> filterByMealSource(
            List<Meal> availableMeals,
            MealSourceEnum source,
            User currentUser) {
        if (source == null || source == MealSourceEnum.ALL) {
            return availableMeals;
        }

        UUID userId = currentUser.getId();
        return switch (source) {
            case ALL -> availableMeals;
            case OWN -> availableMeals.stream()
                    .filter(m -> m.getUser() != null && m.getUser().getId().equals(userId))
                    .collect(Collectors.toList());
            case FAVORITES -> {
                Set<UUID> favoriteIds = userFavoriteMealRepository.findAllMealIdsByUserId(userId);
                yield availableMeals.stream()
                        .filter(m -> favoriteIds.contains(m.getId()))
                        .collect(Collectors.toList());
            }
            case OWN_AND_FAVORITES -> {
                Set<UUID> favoriteIds = userFavoriteMealRepository.findAllMealIdsByUserId(userId);
                yield availableMeals.stream()
                        .filter(m -> (m.getUser() != null && m.getUser().getId().equals(userId))
                                || favoriteIds.contains(m.getId()))
                        .collect(Collectors.toList());
            }
        };
    }

    private double resolveServingsForSlot(
            MacroSummary baseSingleServingMacros,
            double slotTargetCalories,
            DieteticGoalEnum goal,
            boolean autoScale,
            double fixedServings) {

        if (!autoScale || baseSingleServingMacros.calories() <= 0.0 || slotTargetCalories <= 0.0) {
            return round1(fixedServings);
        }

        double rawServings = slotTargetCalories / baseSingleServingMacros.calories();
        double normalizedRaw = Math.round(rawServings * 10000.0) / 10000.0;

        double rounded = switch (goal) {
            case GAIN_WEIGHT -> Math.ceil(normalizedRaw * 10.0) / 10.0;
            case LOSE_WEIGHT -> Math.floor(normalizedRaw * 10.0) / 10.0;
            case MAINTAIN -> Math.round(normalizedRaw * 10.0) / 10.0;
        };

        double clamped = Math.max(MIN_AUTO_SERVINGS, Math.min(MAX_AUTO_SERVINGS, rounded));
        return round1(clamped);
    }

    private DieteticGoalEnum resolveDieteticGoal(Optional<DieteticProfile> profileOpt) {
        return profileOpt
                .map(DieteticProfile::getDieteticGoal)
                .orElse(DieteticGoalEnum.MAINTAIN);
    }

    private MacroSummary scaleMacros(MacroSummary baseMacros, double servings) {
        return new MacroSummary(
                baseMacros.calories() * servings,
                baseMacros.protein() * servings,
                baseMacros.fats() * servings,
                baseMacros.carbs() * servings
        );
    }

    private List<ScaledIngredientDto> buildScaledIngredients(Meal meal, double servings) {
        if (meal.getIngredients() == null || meal.getIngredients().isEmpty()) {
            return List.of();
        }

        int defaultServings = Math.max(1, meal.getDefaultServings());
        double scaleFactor = servings / defaultServings;

        Map<UUID, ScaledIngredientAccumulator> aggregated = new LinkedHashMap<>();
        for (MealIngredient mi : meal.getIngredients()) {
            Ingredient ing = mi.getIngredient();
            if (ing == null) {
                continue;
            }
            ScaledIngredientAccumulator acc = aggregated.computeIfAbsent(
                    ing.getId(),
                    k -> new ScaledIngredientAccumulator(ing.getId(), ing.getName(), ing.getNameEn())
            );
            acc.weightG += mi.getWeightG() * scaleFactor;
        }

        return aggregated.values().stream()
                .map(acc -> ScaledIngredientDto.builder()
                        .ingredientId(acc.ingredientId)
                        .ingredientName(acc.ingredientName)
                        .ingredientNameEn(acc.ingredientNameEn)
                        .weightG(round1(acc.weightG))
                        .build())
                .collect(Collectors.toList());
    }

    private MacroSummary computeDynamicSlotTarget(
            MealTypeEnum slotType,
            MacroSummary dailyTargets,
            MacroSummary remainingDaily,
            List<MealTypeEnum> preferredSlots,
            Set<MealTypeEnum> filledSlotsToday,
            Double targetCaloriesOverride) {

        if (targetCaloriesOverride != null && targetCaloriesOverride > 0) {
            double share = dailyTargets.calories() > 0
                    ? targetCaloriesOverride / dailyTargets.calories()
                    : 0.25;
            return new MacroSummary(
                    targetCaloriesOverride,
                    dailyTargets.protein() * share,
                    dailyTargets.fats() * share,
                    dailyTargets.carbs() * share
            );
        }

        List<MealTypeEnum> unfilledSlots = new ArrayList<>();
        for (MealTypeEnum slot : preferredSlots) {
            if (!filledSlotsToday.contains(slot) || slot == slotType) {
                unfilledSlots.add(slot);
            }
        }
        if (!unfilledSlots.contains(slotType)) {
            unfilledSlots.add(slotType);
        }

        Map<MealTypeEnum, MacroSummary> distributed = distributeTargetsAcrossSlots(remainingDaily, unfilledSlots);
        return distributed.get(slotType);
    }

    private MacroSummary calculateScheduledEntryMacros(ScheduledMeal entry) {
        if (entry.getMeal() != null) {
            // Uses the entry's own ingredients when they were changed for this day
            double calories = 0.0;
            double protein = 0.0;
            double fats = 0.0;
            double carbs = 0.0;
            for (EntryIngredients.Item item : EntryIngredients.forEntry(entry)) {
                Ingredient ing = item.ingredient();
                double factor100g = (item.gramsPerServing() * entry.getServings()) / 100.0;
                calories += safeDouble(ing.getCalories100g()) * factor100g;
                protein += safeDouble(ing.getProtein100g()) * factor100g;
                fats += safeDouble(ing.getFats100g()) * factor100g;
                carbs += safeDouble(ing.getCarbs100g()) * factor100g;
            }
            return new MacroSummary(calories, protein, fats, carbs);
        }
        if (entry.getIngredient() != null) {
            Ingredient ing = entry.getIngredient();
            double factor100g = entry.getServings() / 100.0;
            return new MacroSummary(
                    safeDouble(ing.getCalories100g()) * factor100g,
                    safeDouble(ing.getProtein100g()) * factor100g,
                    safeDouble(ing.getFats100g()) * factor100g,
                    safeDouble(ing.getCarbs100g()) * factor100g
            );
        }
        return new MacroSummary(0, 0, 0, 0);
    }

    private GeneratedMealSlotResponse mapToSlotResponse(ScoredCandidate candidate) {
        Meal meal = candidate.meal();
        MacroSummary m = candidate.macros();
        Ingredient leading = candidate.leadingIngredient();

        return GeneratedMealSlotResponse.builder()
                .mealType(candidate.slotType())
                .mealId(meal.getId())
                .mealName(meal.getName())
                .mealNameEn(meal.getNameEn())
                .servings(candidate.servings())
                .leadingIngredientId(leading != null ? leading.getId() : null)
                .leadingIngredientName(leading != null ? leading.getName() : null)
                .leadingIngredientNameEn(leading != null ? leading.getNameEn() : null)
                .calories(round1(m.calories()))
                .protein(round1(m.protein()))
                .fats(round1(m.fats()))
                .carbs(round1(m.carbs()))
                .totalScore(round1(candidate.totalScore()))
                .nutritionScore(round1(candidate.nutritionScore()))
                .pantryScore(round1(candidate.pantryScore()))
                .recencyScore(round1(candidate.recencyScore()))
                .matchedPantryIngredients(candidate.matchedPantryIngredients())
                .expiringSoonIngredients(candidate.expiringSoonIngredients())
                .ingredients(buildScaledIngredients(meal, candidate.servings()))
                .build();
    }

    private List<Meal> filterExcludedMeals(List<Meal> meals, User currentUser) {
        List<UserExclusion> exclusions = userExclusionRepository.findByUserId(currentUser.getId());
        if (exclusions.isEmpty()) {
            return meals;
        }

        Set<UUID> excludedIngredientIds = new HashSet<>();
        Set<UUID> excludedTagIds = new HashSet<>();
        for (UserExclusion exclusion : exclusions) {
            if (exclusion.getIngredient() != null) {
                excludedIngredientIds.add(exclusion.getIngredient().getId());
            }
            if (exclusion.getTag() != null) {
                excludedTagIds.add(exclusion.getTag().getId());
            }
        }

        return meals.stream()
                .filter(meal -> !containsExcludedIngredient(meal, excludedIngredientIds))
                .filter(meal -> !containsExcludedTag(meal, excludedTagIds))
                .collect(Collectors.toList());
    }

    private boolean containsExcludedIngredient(Meal meal, Set<UUID> excludedIngredientIds) {
        if (excludedIngredientIds.isEmpty()) {
            return false;
        }
        if (meal.getLeadingIngredient() != null
                && excludedIngredientIds.contains(meal.getLeadingIngredient().getId())) {
            return true;
        }
        if (meal.getIngredients() == null) {
            return false;
        }
        for (MealIngredient mi : meal.getIngredients()) {
            if (mi.getIngredient() != null && excludedIngredientIds.contains(mi.getIngredient().getId())) {
                return true;
            }
        }
        return false;
    }

    private boolean containsExcludedTag(Meal meal, Set<UUID> excludedTagIds) {
        if (excludedTagIds.isEmpty() || meal.getTags() == null) {
            return false;
        }
        for (MealTag mt : meal.getTags()) {
            if (mt.getTag() != null && excludedTagIds.contains(mt.getTag().getId())) {
                return true;
            }
        }
        return false;
    }

    private Set<MealTypeEnum> resolveAllowedMealTypesFromTags(Meal meal) {
        Set<MealTypeEnum> allowed = EnumSet.noneOf(MealTypeEnum.class);
        if (meal.getTags() == null || meal.getTags().isEmpty()) {
            return allowed;
        }

        for (MealTag mt : meal.getTags()) {
            if (mt.getTag() == null || mt.getTag().getName() == null) {
                continue;
            }
            String normalized = mt.getTag().getName().trim().toLowerCase(Locale.ROOT);
            for (Map.Entry<MealTypeEnum, Set<String>> entry : MEAL_TYPE_TAG_ALIASES.entrySet()) {
                if (entry.getValue().contains(normalized)) {
                    allowed.add(entry.getKey());
                }
            }
        }
        return allowed;
    }

    private Map<MealTypeEnum, List<Meal>> buildEligibleMealsBySlot(
            List<Meal> eligibleMeals,
            Map<UUID, Set<MealTypeEnum>> allowedSlotsByMealId,
            List<MealTypeEnum> targetSlots,
            List<String> warnings) {

        Map<MealTypeEnum, List<Meal>> result = new LinkedHashMap<>();
        for (MealTypeEnum slot : targetSlots) {
            List<Meal> matching = eligibleMeals.stream()
                    .filter(meal -> {
                        Set<MealTypeEnum> allowed = allowedSlotsByMealId.get(meal.getId());
                        return allowed == null || allowed.isEmpty() || allowed.contains(slot);
                    })
                    .collect(Collectors.toList());

            if (matching.isEmpty()) {
                warnings.add("No meals matched tags for slot " + slot + "; falling back to all eligible meals.");
                result.put(slot, eligibleMeals);
            } else {
                result.put(slot, matching);
            }
        }
        return result;
    }

    /**
     * Removes the requested meals from each slot pool. A slot keeps its full pool when removing
     * them would leave it empty, so regeneration always returns a complete day.
     */
    private void applyRequestedExclusions(
            Map<MealTypeEnum, List<Meal>> eligibleMealsBySlot,
            List<UUID> excludeMealIds,
            List<String> warnings) {

        if (excludeMealIds == null || excludeMealIds.isEmpty()) {
            return;
        }
        Set<UUID> excluded = excludeMealIds.stream()
                .filter(Objects::nonNull)
                .collect(Collectors.toSet());

        for (Map.Entry<MealTypeEnum, List<Meal>> entry : eligibleMealsBySlot.entrySet()) {
            List<Meal> remaining = entry.getValue().stream()
                    .filter(meal -> !excluded.contains(meal.getId()))
                    .collect(Collectors.toList());
            if (remaining.isEmpty()) {
                warnings.add("No other meals available for slot " + entry.getKey() + "; repeating earlier suggestions.");
            } else {
                entry.setValue(remaining);
            }
        }
    }

    /**
     * Adds meals from other days of the unsaved preview to the recency history. Recency is measured
     * backwards from the target date, so a meal planned N days after it is stored as if it was
     * scheduled N days before it (the distance in days is what matters).
     */
    private void mergePreviewContext(
            Map<UUID, LocalDate> lastScheduledByMealId,
            List<MealPlanGenerateRequest.PlannedMealContext> contextMeals,
            LocalDate targetDate) {

        if (contextMeals == null || contextMeals.isEmpty()) {
            return;
        }
        for (MealPlanGenerateRequest.PlannedMealContext context : contextMeals) {
            if (context == null || context.getMealId() == null || context.getDate() == null) {
                continue;
            }
            long distance = Math.abs(ChronoUnit.DAYS.between(context.getDate(), targetDate));
            LocalDate equivalentDate = targetDate.minusDays(Math.max(distance, 1));
            lastScheduledByMealId.merge(
                    context.getMealId(),
                    equivalentDate,
                    (existing, candidate) -> candidate.isAfter(existing) ? candidate : existing
            );
        }
    }

    private List<MealTypeEnum> resolveMealTypes(List<MealTypeEnum> requested, Optional<DieteticProfile> profileOpt) {
        if (requested != null && !requested.isEmpty()) {
            return requested.stream().filter(Objects::nonNull).distinct().collect(Collectors.toList());
        }
        if (profileOpt.isPresent()
                && profileOpt.get().getPreferredMealTypes() != null
                && !profileOpt.get().getPreferredMealTypes().isEmpty()) {
            return profileOpt.get().getPreferredMealTypes().stream()
                    .filter(Objects::nonNull)
                    .distinct()
                    .sorted(Comparator.comparingInt(Enum::ordinal))
                    .collect(Collectors.toList());
        }
        return DEFAULT_MEAL_TYPES;
    }

    private MacroSummary resolveDailyTargets(Optional<DieteticProfile> profileOpt, List<String> warnings) {
        if (profileOpt.isPresent() && profileOpt.get().getTargetCalories() > 0) {
            DieteticProfile p = profileOpt.get();
            return new MacroSummary(
                    p.getTargetCalories(),
                    p.getTargetProteinG(),
                    p.getTargetFatsG(),
                    p.getTargetCarbsG()
            );
        }
        warnings.add("DieteticProfile not configured; using default daily target (2000 kcal).");
        return new MacroSummary(2000.0, 120.0, 65.0, 230.0);
    }

    private Map<MealTypeEnum, MacroSummary> distributeTargetsAcrossSlots(
            MacroSummary dailyTargets,
            List<MealTypeEnum> slots) {
        double weightSum = 0.0;
        for (MealTypeEnum slot : slots) {
            weightSum += DEFAULT_SLOT_WEIGHTS.getOrDefault(slot, 0.20);
        }

        Map<MealTypeEnum, MacroSummary> result = new LinkedHashMap<>();
        for (MealTypeEnum slot : slots) {
            double share = DEFAULT_SLOT_WEIGHTS.getOrDefault(slot, 0.20) / weightSum;
            result.put(slot, new MacroSummary(
                    dailyTargets.calories() * share,
                    dailyTargets.protein() * share,
                    dailyTargets.fats() * share,
                    dailyTargets.carbs() * share
            ));
        }
        return result;
    }

    private ScoredCandidate scoreCandidate(
            Meal meal,
            MealTypeEnum slotType,
            double servings,
            MacroSummary mealMacros,
            Ingredient leadingIngredient,
            MacroSummary slotTarget,
            Map<UUID, PantryStockInfo> simulatedPantry,
            boolean prioritizePantry,
            Map<UUID, LocalDate> lastScheduledByMealId,
            LocalDate currentDate) {

        double kcalFit = closenessRatio(mealMacros.calories(), slotTarget.calories());
        double kcalScore = kcalFit * MAX_CALORIE_SCORE;

        double macroRatioSum = 0.0;
        int macroCount = 0;
        if (slotTarget.protein() > 0) {
            macroRatioSum += closenessRatio(mealMacros.protein(), slotTarget.protein());
            macroCount++;
        }
        if (slotTarget.fats() > 0) {
            macroRatioSum += closenessRatio(mealMacros.fats(), slotTarget.fats());
            macroCount++;
        }
        if (slotTarget.carbs() > 0) {
            macroRatioSum += closenessRatio(mealMacros.carbs(), slotTarget.carbs());
            macroCount++;
        }
        double macroScore = macroCount > 0 ? (macroRatioSum / macroCount) * MAX_MACRO_SCORE : MAX_MACRO_SCORE;
        double nutritionScore = kcalScore + macroScore;

        List<PantryNeed> pantryNeeds = prioritizePantry ? buildPantryNeeds(meal, servings) : List.of();
        PantryOutcome pantry = evaluatePantry(pantryNeeds, simulatedPantry, Map.of());
        double pantryScore = pantry.score();
        List<String> matchedPantry = pantry.matched();
        List<String> expiringSoon = pantry.expiringSoon();

        double recencyScore;
        LocalDate lastUsed = lastScheduledByMealId.get(meal.getId());
        if (lastUsed == null) {
            recencyScore = MAX_RECENCY_SCORE;
        } else {
            long daysSince = ChronoUnit.DAYS.between(lastUsed, currentDate);
            if (daysSince <= 0) {
                recencyScore = 0.0;
            } else {
                recencyScore = Math.min(1.0, daysSince / RECENCY_FULL_RECOVERY_DAYS) * MAX_RECENCY_SCORE;
            }
        }

        double totalScore = nutritionScore + pantryScore + recencyScore;
        return new ScoredCandidate(
                meal,
                slotType,
                servings,
                mealMacros,
                leadingIngredient,
                totalScore,
                nutritionScore,
                pantryScore,
                recencyScore,
                matchedPantry,
                expiringSoon,
                pantryNeeds
        );
    }

    /*
     * Grams of every recipe ingredient needed for the planned servings.
     */
    private List<PantryNeed> buildPantryNeeds(Meal meal, double servings) {
        if (meal.getIngredients() == null || meal.getIngredients().isEmpty()) {
            return List.of();
        }
        double scaleFactor = servings / Math.max(1, meal.getDefaultServings());
        List<PantryNeed> needs = new ArrayList<>();
        for (MealIngredient mi : meal.getIngredients()) {
            Ingredient ing = mi.getIngredient();
            if (ing == null) {
                continue;
            }
            needs.add(new PantryNeed(ing.getId(), ing.getName(), mi.getWeightG() * scaleFactor));
        }
        return needs;
    }

    /*
     * Scores how well the pantry covers a meal. Each ingredient counts by the share of its needed amount
     * that is in stock (stock already claimed by earlier meals of the same day is left out), and is listed
     * as matched or expiring only when the stock covers the whole amount.
     */
    private PantryOutcome evaluatePantry(
            List<PantryNeed> needs,
            Map<UUID, PantryStockInfo> pantry,
            Map<UUID, Double> claimedGrams) {
        if (needs.isEmpty() || pantry.isEmpty()) {
            return new PantryOutcome(0.0, new ArrayList<>(), new ArrayList<>());
        }

        double coverageSum = 0.0;
        double urgencyPoints = 0.0;
        List<String> matched = new ArrayList<>();
        List<String> expiringSoon = new ArrayList<>();

        for (PantryNeed need : needs) {
            PantryStockInfo stock = pantry.get(need.ingredientId());
            if (stock == null || !stock.isAvailable()) {
                continue;
            }
            double coverage;
            if (stock.hasUnknownWeight) {
                // Stock without a known weight cannot be measured, so it is treated as enough
                coverage = 1.0;
            } else {
                double available = stock.remainingGrams - claimedGrams.getOrDefault(need.ingredientId(), 0.0);
                if (available <= 0.0) {
                    continue;
                }
                coverage = need.grams() > 0.0 ? Math.min(1.0, available / need.grams()) : 1.0;
            }
            coverageSum += coverage;
            boolean enough = coverage >= FULL_COVERAGE_RATIO;
            if (enough) {
                matched.add(need.name());
            }

            if (stock.minDaysUntilExpiration != null) {
                if (stock.minDaysUntilExpiration <= EXPIRING_SOON_DAYS) {
                    urgencyPoints += 10.0 * coverage;
                    if (enough) {
                        expiringSoon.add(need.name());
                    }
                } else if (stock.minDaysUntilExpiration <= EXPIRING_WEEK_DAYS) {
                    urgencyPoints += 5.0 * coverage;
                }
            }
        }

        double coverageScore = (coverageSum / needs.size()) * MAX_PANTRY_COVERAGE_SCORE;
        double score = coverageScore + Math.min(MAX_PANTRY_URGENCY_SCORE, urgencyPoints);
        return new PantryOutcome(score, matched, expiringSoon);
    }

    /*
     * Rescores the pantry part of a day's meals in slot order, so meals of the same day
     * do not count on the same stock twice. Returns the candidates with adjusted scores.
     */
    private List<ScoredCandidate> applySharedPantry(List<ScoredCandidate> combo, Map<UUID, PantryStockInfo> pantry) {
        if (pantry.isEmpty()) {
            return combo;
        }
        Map<UUID, Double> claimed = new HashMap<>();
        List<ScoredCandidate> adjusted = new ArrayList<>(combo.size());
        for (ScoredCandidate candidate : combo) {
            if (claimed.isEmpty()) {
                adjusted.add(candidate);
            } else {
                PantryOutcome outcome = evaluatePantry(candidate.pantryNeeds(), pantry, claimed);
                adjusted.add(new ScoredCandidate(
                        candidate.meal(),
                        candidate.slotType(),
                        candidate.servings(),
                        candidate.macros(),
                        candidate.leadingIngredient(),
                        candidate.totalScore() - candidate.pantryScore() + outcome.score(),
                        candidate.nutritionScore(),
                        outcome.score(),
                        candidate.recencyScore(),
                        outcome.matched(),
                        outcome.expiringSoon(),
                        candidate.pantryNeeds()
                ));
            }
            for (PantryNeed need : candidate.pantryNeeds()) {
                if (pantry.containsKey(need.ingredientId())) {
                    claimed.merge(need.ingredientId(), need.grams(), Double::sum);
                }
            }
        }
        return adjusted;
    }

    /*
     * Pantry score lost by a combination because its meals share the same stock.
     */
    private double sharedPantryLoss(List<ScoredCandidate> combo, Map<UUID, PantryStockInfo> pantry) {
        if (pantry.isEmpty()) {
            return 0.0;
        }
        double before = 0.0;
        double after = 0.0;
        List<ScoredCandidate> adjusted = applySharedPantry(combo, pantry);
        for (int i = 0; i < combo.size(); i++) {
            before += combo.get(i).pantryScore();
            after += adjusted.get(i).pantryScore();
        }
        return before - after;
    }

    private DaySelectionResult findBestDayCombination(
            List<List<ScoredCandidate>> topKPerSlot,
            MacroSummary dailyTargets,
            DieteticGoalEnum goal,
            double calorieTolerance,
            Map<UUID, PantryStockInfo> pantry,
            LocalDate date,
            List<String> warnings) {

        double dailyTargetCalories = dailyTargets.calories();
        double toleranceBelow = goal == DieteticGoalEnum.GAIN_WEIGHT
                ? Math.min(calorieTolerance, GOAL_OPPOSITE_SIDE_TOLERANCE)
                : calorieTolerance;
        double toleranceAbove = goal == DieteticGoalEnum.LOSE_WEIGHT
                ? Math.min(calorieTolerance, GOAL_OPPOSITE_SIDE_TOLERANCE)
                : calorieTolerance;
        double minCalories = dailyTargetCalories * (1.0 - toleranceBelow);
        double maxCalories = dailyTargetCalories * (1.0 + toleranceAbove);

        CombinationSearchState state = new CombinationSearchState(dailyTargets, goal, minCalories, maxCalories, pantry);
        searchCombinationsRecursive(
                0,
                topKPerSlot,
                new ArrayList<>(),
                new HashSet<>(),
                new HashSet<>(),
                0.0,
                0.0,
                true,
                true,
                state
        );

        DaySelectionResult best = pickBestResult(state, calorieTolerance, date, warnings);
        // Meals later in the day get pantry matches only for stock left by earlier meals
        return new DaySelectionResult(applySharedPantry(best.chosenCandidates(), pantry), best.totalScore());
    }

    private DaySelectionResult pickBestResult(
            CombinationSearchState state,
            double calorieTolerance,
            LocalDate date,
            List<String> warnings) {
        if (state.bestStrict != null) {
            return state.bestStrict;
        }
        if (state.bestRelaxedCalories != null) {
            warnings.add(date + ": no combination within calorie tolerance ("
                    + Math.round(calorieTolerance * 100) + "%); selected closest match with distinct leading ingredients.");
            return state.bestRelaxedCalories;
        }
        if (state.bestUniqueMeals != null) {
            warnings.add(date + ": not enough meals with distinct leading ingredients; repeated a leading ingredient.");
            return state.bestUniqueMeals;
        }
        warnings.add(date + ": not enough distinct meals for all daily slots; repeated a meal.");
        return state.bestAny;
    }

    private void searchCombinationsRecursive(
            int slotIndex,
            List<List<ScoredCandidate>> topKPerSlot,
            List<ScoredCandidate> currentCombo,
            Set<UUID> usedMealIds,
            Set<UUID> usedLeadingIds,
            double currentScore,
            double currentCalories,
            boolean allUniqueMeals,
            boolean allUniqueLeading,
            CombinationSearchState state) {

        if (slotIndex == topKPerSlot.size()) {
            boolean withinCalorieTolerance = currentCalories >= state.minCalories
                    && currentCalories <= state.maxCalories;
            double caloriePenalty = calorieDeviationPenalty(currentCalories, state.targetCalories, state.goal);
            // Meal scores only check macros per slot, so the day total is balanced here,
            // and pantry stock shared by several meals of the day is counted once
            double balancedScore = currentScore - dayMacroPenalty(currentCombo, state.targetMacros)
                    - sharedPantryLoss(currentCombo, state.pantry);
            double adjustedScore = balancedScore - caloriePenalty;

            if (allUniqueMeals && allUniqueLeading && withinCalorieTolerance) {
                if (state.bestStrict == null || balancedScore > state.bestStrictScore) {
                    state.bestStrict = new DaySelectionResult(new ArrayList<>(currentCombo), currentScore);
                    state.bestStrictScore = balancedScore;
                }
            }
            if (allUniqueMeals && allUniqueLeading) {
                if (state.bestRelaxedCalories == null || adjustedScore > state.bestRelaxedCaloriesScore) {
                    state.bestRelaxedCalories = new DaySelectionResult(new ArrayList<>(currentCombo), currentScore);
                    state.bestRelaxedCaloriesScore = adjustedScore;
                }
            }
            if (allUniqueMeals) {
                if (state.bestUniqueMeals == null || adjustedScore > state.bestUniqueMealsScore) {
                    state.bestUniqueMeals = new DaySelectionResult(new ArrayList<>(currentCombo), currentScore);
                    state.bestUniqueMealsScore = adjustedScore;
                }
            }
            if (state.bestAny == null || adjustedScore > state.bestAnyScore) {
                state.bestAny = new DaySelectionResult(new ArrayList<>(currentCombo), currentScore);
                state.bestAnyScore = adjustedScore;
            }
            return;
        }

        for (ScoredCandidate candidate : topKPerSlot.get(slotIndex)) {
            UUID mealId = candidate.meal().getId();
            UUID leadingId = candidate.leadingIngredient() != null ? candidate.leadingIngredient().getId() : null;

            boolean addedMeal = usedMealIds.add(mealId);
            boolean addedLeading = leadingId != null && usedLeadingIds.add(leadingId);
            boolean nextUniqueMeals = allUniqueMeals && addedMeal;
            boolean nextUniqueLeading = allUniqueLeading && (leadingId == null || addedLeading);

            currentCombo.add(candidate);
            searchCombinationsRecursive(
                    slotIndex + 1,
                    topKPerSlot,
                    currentCombo,
                    usedMealIds,
                    usedLeadingIds,
                    currentScore + candidate.totalScore(),
                    currentCalories + candidate.macros().calories(),
                    nextUniqueMeals,
                    nextUniqueLeading,
                    state
            );
            currentCombo.remove(currentCombo.size() - 1);

            if (addedMeal) {
                usedMealIds.remove(mealId);
            }
            if (addedLeading) {
                usedLeadingIds.remove(leadingId);
            }
        }
    }

    private Map<UUID, PantryStockInfo> loadActivePantryStock(User currentUser) {
        Optional<Pantry> pantryOpt = pantryRepository.findByUserId(currentUser.getId());
        if (pantryOpt.isEmpty()) {
            return new HashMap<>();
        }

        LocalDate today = LocalDate.now();
        List<PantryItem> items = pantryItemRepository.findAllByPantryIdOrderByExpirationDate(pantryOpt.get().getId());
        Map<UUID, PantryStockInfo> stockMap = new HashMap<>();

        for (PantryItem pi : items) {
            if (pi.getIngredient() == null) {
                continue;
            }
            if (pi.getExpirationDate() != null && pi.getExpirationDate().isBefore(today)) {
                continue;
            }

            UUID ingId = pi.getIngredient().getId();
            Long daysLeft = pi.getExpirationDate() != null
                    ? ChronoUnit.DAYS.between(today, pi.getExpirationDate())
                    : null;

            PantryStockInfo info = stockMap.computeIfAbsent(ingId, k -> new PantryStockInfo());
            Double grams = UnitConverter.toGrams(pi.getAmount(), pi.getUnit(), pi.getIngredient());
            if (grams != null) {
                info.remainingGrams += grams;
            } else {
                info.hasUnknownWeight = true;
            }
            if (daysLeft != null && (info.minDaysUntilExpiration == null || daysLeft < info.minDaysUntilExpiration)) {
                info.minDaysUntilExpiration = daysLeft;
            }
        }
        return stockMap;
    }

    private void consumeSimulatedPantry(ScoredCandidate chosen, Map<UUID, PantryStockInfo> simulatedPantry) {
        for (PantryNeed need : chosen.pantryNeeds()) {
            PantryStockInfo stock = simulatedPantry.get(need.ingredientId());
            if (stock != null && stock.remainingGrams > 0) {
                stock.remainingGrams = Math.max(0.0, stock.remainingGrams - need.grams());
            }
        }
    }

    private Map<UUID, LocalDate> loadRecentMealHistory(User currentUser, LocalDate targetDate) {
        LocalDate lookbackStart = targetDate.minusDays(RECENCY_LOOKBACK_DAYS);
        LocalDate lookbackEnd = targetDate.minusDays(1);

        List<ScheduledMeal> recentEntries = scheduledMealRepository
                .findByUserIdAndScheduledDateBetweenOrderByScheduledDateAscCreatedAtAsc(
                        currentUser.getId(),
                        lookbackStart,
                        lookbackEnd
                );

        Map<UUID, LocalDate> lastUsedByMealId = new HashMap<>();
        for (ScheduledMeal entry : recentEntries) {
            if (entry.getMeal() != null) {
                lastUsedByMealId.merge(
                        entry.getMeal().getId(),
                        entry.getScheduledDate(),
                        (existing, candidate) -> candidate.isAfter(existing) ? candidate : existing
                );
            }
        }
        return lastUsedByMealId;
    }

    private Ingredient resolveEffectiveLeadingIngredient(Meal meal) {
        if (meal.getLeadingIngredient() != null) {
            return meal.getLeadingIngredient();
        }
        if (meal.getIngredients() == null || meal.getIngredients().isEmpty()) {
            return null;
        }
        return meal.getIngredients().stream()
                .filter(mi -> mi.getIngredient() != null)
                .max(Comparator.comparingDouble(MealIngredient::getWeightG))
                .map(MealIngredient::getIngredient)
                .orElse(null);
    }

    private MacroSummary calculateScaledMacros(Meal meal, double plannedServings) {
        if (meal.getIngredients() == null || meal.getIngredients().isEmpty()) {
            return new MacroSummary(0, 0, 0, 0);
        }

        int defaultServings = Math.max(1, meal.getDefaultServings());
        double scaleFactor = plannedServings / defaultServings;

        double calories = 0.0;
        double protein = 0.0;
        double fats = 0.0;
        double carbs = 0.0;

        for (MealIngredient mi : meal.getIngredients()) {
            Ingredient ing = mi.getIngredient();
            if (ing == null) {
                continue;
            }
            double factor100g = (mi.getWeightG() * scaleFactor) / 100.0;
            calories += safeDouble(ing.getCalories100g()) * factor100g;
            protein += safeDouble(ing.getProtein100g()) * factor100g;
            fats += safeDouble(ing.getFats100g()) * factor100g;
            carbs += safeDouble(ing.getCarbs100g()) * factor100g;
        }

        return new MacroSummary(calories, protein, fats, carbs);
    }

    /**
     * Penalty for a day whose total macronutrients drift away from the daily targets.
     * Each macro adds its relative deviation, weighted by direction (excess or deficit).
     */
    private double dayMacroPenalty(List<ScoredCandidate> combo, MacroSummary targets) {
        double protein = 0.0;
        double fats = 0.0;
        double carbs = 0.0;
        for (ScoredCandidate candidate : combo) {
            protein += candidate.macros().protein();
            fats += candidate.macros().fats();
            carbs += candidate.macros().carbs();
        }

        double penalty = 0.0;
        penalty += directionalDeviation(fats, targets.fats(), FAT_EXCESS_WEIGHT, FAT_DEFICIT_WEIGHT);
        penalty += directionalDeviation(protein, targets.protein(), PROTEIN_EXCESS_WEIGHT, PROTEIN_DEFICIT_WEIGHT);
        penalty += directionalDeviation(carbs, targets.carbs(), CARBS_DEVIATION_WEIGHT, CARBS_DEVIATION_WEIGHT);
        return penalty * DAY_MACRO_PENALTY_WEIGHT;
    }

    /**
     * Penalty for a day whose calories differ from the target. A deviation against the user's goal
     * (over the target when losing weight, under it when gaining) costs twice as much.
     */
    private double calorieDeviationPenalty(double calories, double targetCalories, DieteticGoalEnum goal) {
        double relative = (calories - targetCalories) / Math.max(targetCalories, 1.0);
        boolean againstGoal = (goal == DieteticGoalEnum.LOSE_WEIGHT && relative > 0)
                || (goal == DieteticGoalEnum.GAIN_WEIGHT && relative < 0);
        double weight = againstGoal ? CALORIE_PENALTY_AGAINST_GOAL_WEIGHT : CALORIE_PENALTY_WEIGHT;
        return Math.abs(relative) * weight;
    }

    private double directionalDeviation(double actual, double target, double excessWeight, double deficitWeight) {
        if (target <= 0) {
            return 0.0;
        }
        double relative = (actual - target) / target;
        return relative > 0 ? relative * excessWeight : -relative * deficitWeight;
    }

    private double closenessRatio(double actual, double target) {
        if (target <= 0) {
            return 1.0;
        }
        return Math.max(0.0, 1.0 - Math.abs(actual - target) / target);
    }

    private double safeDouble(Double value) {
        return value != null ? value : 0.0;
    }

    private double round1(double value) {
        return Math.round(value * 10.0) / 10.0;
    }

    private record SlotKey(LocalDate date, MealTypeEnum mealType) {
    }

    private record MacroSummary(double calories, double protein, double fats, double carbs) {
    }

    private record ScoredCandidate(
            Meal meal,
            MealTypeEnum slotType,
            double servings,
            MacroSummary macros,
            Ingredient leadingIngredient,
            double totalScore,
            double nutritionScore,
            double pantryScore,
            double recencyScore,
            List<String> matchedPantryIngredients,
            List<String> expiringSoonIngredients,
            List<PantryNeed> pantryNeeds
    ) {
    }

    private record PantryNeed(UUID ingredientId, String name, double grams) {
    }

    private record PantryOutcome(double score, List<String> matched, List<String> expiringSoon) {
    }

    private record DaySelectionResult(List<ScoredCandidate> chosenCandidates, double totalScore) {
    }

    private static class ScaledIngredientAccumulator {
        final UUID ingredientId;
        final String ingredientName;
        final String ingredientNameEn;
        double weightG = 0.0;

        ScaledIngredientAccumulator(UUID ingredientId, String ingredientName, String ingredientNameEn) {
            this.ingredientId = ingredientId;
            this.ingredientName = ingredientName;
            this.ingredientNameEn = ingredientNameEn;
        }
    }

    private static class PantryStockInfo {
        double remainingGrams = 0.0;
        // Stock in a unit with no known weight (e.g. pieces of a product without a piece weight)
        boolean hasUnknownWeight = false;
        Long minDaysUntilExpiration = null;

        boolean isAvailable() {
            return remainingGrams > 0.0 || hasUnknownWeight;
        }
    }

    private static class CombinationSearchState {
        final double targetCalories;
        final MacroSummary targetMacros;
        final DieteticGoalEnum goal;
        final double minCalories;
        final double maxCalories;
        final Map<UUID, PantryStockInfo> pantry;

        DaySelectionResult bestStrict;
        double bestStrictScore = Double.NEGATIVE_INFINITY;
        DaySelectionResult bestRelaxedCalories;
        double bestRelaxedCaloriesScore = Double.NEGATIVE_INFINITY;
        DaySelectionResult bestUniqueMeals;
        double bestUniqueMealsScore = Double.NEGATIVE_INFINITY;
        DaySelectionResult bestAny;
        double bestAnyScore = Double.NEGATIVE_INFINITY;

        CombinationSearchState(
                MacroSummary targetMacros,
                DieteticGoalEnum goal,
                double minCalories,
                double maxCalories,
                Map<UUID, PantryStockInfo> pantry) {
            this.targetCalories = targetMacros.calories();
            this.targetMacros = targetMacros;
            this.goal = goal;
            this.minCalories = minCalories;
            this.maxCalories = maxCalories;
            this.pantry = pantry;
        }
    }
}