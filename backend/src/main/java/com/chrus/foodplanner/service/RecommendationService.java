package com.chrus.foodplanner.service;

import com.chrus.foodplanner.dto.*;
import com.chrus.foodplanner.exception.ResourceNotFoundException;
import com.chrus.foodplanner.model.*;
import com.chrus.foodplanner.model.enums.DieteticGoalEnum;
import com.chrus.foodplanner.model.enums.MealSourceEnum;
import com.chrus.foodplanner.model.enums.MealTypeEnum;
import com.chrus.foodplanner.repository.*;
import com.chrus.foodplanner.util.EntryIngredients;
import com.chrus.foodplanner.util.PantryReservation;
import com.chrus.foodplanner.util.UnitConverter;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDate;
import java.time.temporal.ChronoUnit;
import java.util.*;
import java.util.stream.Collectors;

/**
 * Service responsible for generating meal plans and recommending single meals or replacements.
 * Meals are scored by how well they match the nutritional targets, how much they use products from the pantry
 * (Zero Waste) and how recently they were planned. User exclusions are always respected, and servings can be
 * scaled to the dietetic goal. A generated plan is only a preview until the user approves it.
 */
@Service
@RequiredArgsConstructor
public class RecommendationService {

    /** Maximum number of days that can be planned at once. */
    private static final int MAX_PLAN_DAYS = 31;

    /** Number of best meals per slot considered when combining a whole day. */
    private static final int TOP_K_PER_SLOT = 6;

    /** Number of past days checked for recently planned meals. */
    private static final int RECENCY_LOOKBACK_DAYS = 7;

    /** Number of days after which a repeated meal gets the full recency score again. */
    private static final double RECENCY_FULL_RECOVERY_DAYS = 7.0;

    /** Products with at most this many days left get the most urgency points. */
    private static final long EXPIRING_SOON_DAYS = 3;

    /** Products with at most this many days left get half of the urgency points. */
    private static final long EXPIRING_WEEK_DAYS = 7;

    /** Smallest number of servings that automatic scaling can choose. */
    private static final double MIN_AUTO_SERVINGS = 0.5;

    /** Largest number of servings that automatic scaling can choose. */
    private static final double MAX_AUTO_SERVINGS = 2.5;

    /** Maximum points for matching the calorie target of a slot. */
    private static final double MAX_CALORIE_SCORE = 30.0;

    /** Maximum points for matching the macronutrient targets of a slot. */
    private static final double MAX_MACRO_SCORE = 20.0;

    /** Maximum points for having the ingredients of a meal in the pantry. */
    private static final double MAX_PANTRY_COVERAGE_SCORE = 15.0;

    /** Maximum points for using pantry products that expire soon. */
    private static final double MAX_PANTRY_URGENCY_SCORE = 15.0;

    /** Maximum points for a meal that has not been planned recently. */
    private static final double MAX_RECENCY_SCORE = 20.0;

    /** Day-level macro balance: penalty points per 100% relative deviation of the day's total from its target. */
    private static final double DAY_MACRO_PENALTY_WEIGHT = 60.0;

    /** Weight of exceeding the fat target; it is penalized the most. */
    private static final double FAT_EXCESS_WEIGHT = 1.0;

    /** Weight of not reaching the fat target. */
    private static final double FAT_DEFICIT_WEIGHT = 0.5;

    /** Weight of exceeding the protein target; it is penalized the least, as the least harmful deviation. */
    private static final double PROTEIN_EXCESS_WEIGHT = 0.25;

    /** Weight of not reaching the protein target. */
    private static final double PROTEIN_DEFICIT_WEIGHT = 0.5;

    /** Weight of any deviation from the carbohydrate target. */
    private static final double CARBS_DEVIATION_WEIGHT = 0.5;

    /**
     * Largest calorie deviation allowed against the goal: over the target when losing weight,
     * under it when gaining weight. Maintenance uses the same tolerance on both sides.
     */
    private static final double GOAL_OPPOSITE_SIDE_TOLERANCE = 0.03;

    /** Penalty points per 100% deviation from the calorie target. */
    private static final double CALORIE_PENALTY_WEIGHT = 50.0;

    /** Penalty points per 100% deviation from the calorie target in the direction opposite to the goal. */
    private static final double CALORIE_PENALTY_AGAINST_GOAL_WEIGHT = 100.0;

    /** Share of the needed amount that counts as "enough"; absorbs rounding of scaled servings. */
    private static final double FULL_COVERAGE_RATIO = 0.999;

    /**
     * Smallest target of an empty slot, as a share of its usual target. It keeps the choice of small meals
     * possible when the meals already scheduled use up almost the whole daily target.
     */
    private static final double MIN_SLOT_TARGET_SHARE = 0.2;

    /** Meals of the day planned when neither the request nor the profile specifies them. */
    private static final List<MealTypeEnum> DEFAULT_MEAL_TYPES = List.of(
            MealTypeEnum.BREAKFAST,
            MealTypeEnum.LUNCH,
            MealTypeEnum.DINNER
    );

    /** Share of the daily targets assigned to each meal of the day. */
    private static final Map<MealTypeEnum, Double> DEFAULT_SLOT_WEIGHTS = Map.of(
            MealTypeEnum.BREAKFAST, 0.25,
            MealTypeEnum.SECOND_BREAKFAST, 0.10,
            MealTypeEnum.LUNCH, 0.35,
            MealTypeEnum.SNACK, 0.10,
            MealTypeEnum.DINNER, 0.20
    );

    /** Tag names (Polish and English) that assign a meal to a specific meal of the day. */
    private static final Map<MealTypeEnum, Set<String>> MEAL_TYPE_TAG_ALIASES = Map.of(
            MealTypeEnum.BREAKFAST, Set.of("breakfast", "śniadanie", "sniadanie"),
            MealTypeEnum.SECOND_BREAKFAST, Set.of("second_breakfast", "second breakfast", "drugie śniadanie", "drugie sniadanie"),
            MealTypeEnum.LUNCH, Set.of("lunch", "obiad"),
            MealTypeEnum.SNACK, Set.of("snack", "przekąska", "przekaska", "podwieczorek"),
            MealTypeEnum.DINNER, Set.of("dinner", "kolacja")
    );

    /** Provides the meals available to the user. */
    private final MealRepository mealRepository;

    /** Provides the nutritional targets, goal and preferred meals of the day. */
    private final DieteticProfileRepository dieteticProfileRepository;

    /** Provides the ingredients and tags excluded by the user. */
    private final UserExclusionRepository userExclusionRepository;

    /** Provides the user's favorite meals. */
    private final UserFavoriteMealRepository userFavoriteMealRepository;

    /** Used to find the user's pantry. */
    private final PantryRepository pantryRepository;

    /** Provides the products stored in the pantry. */
    private final PantryItemRepository pantryItemRepository;

    /** Provides the meals already planned and saves the approved plan. */
    private final ScheduledMealRepository scheduledMealRepository;

    /** Returns servings and pantry products used by the entries that a plan replaces. */
    private final ScheduledMealService scheduledMealService;

    /**
     * Generates a plan preview for the given date range without saving it.
     * Entries that stay in the schedule are kept as they are: all of them when only empty slots are filled,
     * or those outside the generated slots and those in slots with a meal already moved to the diary when the plan
     * replaces existing entries. Their nutritional values, meals, leading ingredients and pantry products
     * are taken into account, so the new meals complete the day.
     * Entries added directly in the diary are not a part of the plan and are ignored.
     * Days are built one after another: meals are scored for each slot, and then the best combination
     * for the whole day is chosen, preferably within the calorie tolerance and with different leading ingredients.
     * The pantry stock used and the meals chosen on earlier days are taken into account on the next ones.
     * Pantry products needed for meals planned before the first day of the range are treated as unavailable,
     * and so are those needed for the other days of the current preview when a single day is generated again.
     *
     * @param request     the date range, meal source, slots and other generation settings
     * @param currentUser the currently authenticated user
     * @return the generated days with warnings about conditions that could not be met
     * @throws IllegalArgumentException if the date range is invalid or no meals meet the requirements
     */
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

        Optional<DieteticProfile> profileOpt = dieteticProfileRepository.findByUserId(currentUser.getId());
        DieteticGoalEnum dieteticGoal = resolveDieteticGoal(profileOpt);
        List<MealTypeEnum> targetSlots = resolveMealTypes(request.getMealTypes(), profileOpt);
        MacroSummary dailyTargets = resolveDailyTargets(profileOpt, warnings);
        Map<LocalDate, List<ScheduledMeal>> keptEntriesByDate = loadKeptEntries(
                currentUser,
                dateFrom,
                dateTo,
                targetSlots,
                Boolean.TRUE.equals(request.getOverwriteExisting())
        );
        Map<LocalDate, List<MealTypeEnum>> emptySlotsByDate = new HashMap<>();
        Set<MealTypeEnum> neededSlots = new HashSet<>();
        for (LocalDate date = dateFrom; !date.isAfter(dateTo); date = date.plusDays(1)) {
            List<MealTypeEnum> emptySlots = findEmptySlots(targetSlots, keptEntriesByDate.getOrDefault(date, List.of()));
            emptySlotsByDate.put(date, emptySlots);
            neededSlots.addAll(emptySlots);
        }

        boolean autoScaleServings = !Boolean.FALSE.equals(request.getAutoScaleServings());
        double fixedServingsPerMeal = request.getServingsPerMeal() != null ? request.getServingsPerMeal() : 1.0;
        boolean prioritizePantry = !Boolean.FALSE.equals(request.getPrioritizePantry());
        double calorieTolerance = (request.getCalorieTolerancePercent() != null
                ? request.getCalorieTolerancePercent()
                : 5) / 100.0;

        Map<UUID, MacroSummary> baseMacrosByMealId = new HashMap<>();
        Map<UUID, Ingredient> leadingByMealId = new HashMap<>();
        Map<UUID, Set<MealTypeEnum>> allowedSlotsByMealId = new HashMap<>();
        for (Meal meal : eligibleMeals) {
            baseMacrosByMealId.put(meal.getId(), calculateScaledMacros(meal, 1.0));
            leadingByMealId.put(meal.getId(), resolveEffectiveLeadingIngredient(meal));
            allowedSlotsByMealId.put(meal.getId(), resolveAllowedMealTypesFromTags(meal));
        }

        Map<MealTypeEnum, List<Meal>> eligibleMealsBySlot = buildEligibleMealsBySlot(
                eligibleMeals,
                allowedSlotsByMealId,
                targetSlots.stream().filter(neededSlots::contains).collect(Collectors.toList()),
                warnings
        );

        applyRequestedExclusions(eligibleMealsBySlot, request.getExcludeMealIds(), warnings);

        Map<UUID, PantryStockInfo> simulatedPantry = prioritizePantry
                ? loadFreePantryStock(currentUser, dateFrom.minusDays(1), null,
                buildPreviewEntries(request.getContextMeals(), availableMeals))
                : new HashMap<>();

        Map<UUID, LocalDate> lastScheduledByMealId = loadRecentMealHistory(currentUser, dateFrom);
        mergePreviewContext(lastScheduledByMealId, request.getContextMeals(), dateFrom);

        List<GeneratedDayPlanResponse> generatedDays = new ArrayList<>();

        for (LocalDate currentDate = dateFrom; !currentDate.isAfter(dateTo); currentDate = currentDate.plusDays(1)) {
            List<MealTypeEnum> emptySlots = emptySlotsByDate.get(currentDate);
            KeptDaySummary kept = summarizeKeptEntries(keptEntriesByDate.getOrDefault(currentDate, List.of()));
            Map<MealTypeEnum, MacroSummary> slotTargets = computeEmptySlotTargets(dailyTargets, kept, emptySlots);
            Map<UUID, LocalDate> recentMeals = withKeptMealsOfLaterDays(
                    lastScheduledByMealId,
                    keptEntriesByDate,
                    currentDate
            );
            if (prioritizePantry) {
                consumeKeptEntries(kept.entries(), simulatedPantry);
            }

            List<List<ScoredCandidate>> topKPerSlot = new ArrayList<>();
            for (MealTypeEnum slotType : emptySlots) {
                MacroSummary slotTarget = slotTargets.get(slotType);
                List<Meal> slotPool = withoutKeptMeals(eligibleMealsBySlot.get(slotType), kept, leadingByMealId);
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
                            recentMeals,
                            currentDate
                    );
                    scoredForSlot.add(candidate);
                }

                scoredForSlot.sort(Comparator.comparingDouble(ScoredCandidate::totalScore).reversed());
                int limit = Math.min(TOP_K_PER_SLOT, scoredForSlot.size());
                topKPerSlot.add(new ArrayList<>(scoredForSlot.subList(0, limit)));
            }

            DaySelectionResult dayResult = findBestDayCombination(
                    topKPerSlot,
                    kept,
                    dailyTargets,
                    dieteticGoal,
                    calorieTolerance,
                    simulatedPantry,
                    currentDate,
                    warnings
            );

            for (UUID keptMealId : kept.mealIds()) {
                lastScheduledByMealId.put(keptMealId, currentDate);
            }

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

    /**
     * Loads the entries that stay in the schedule next to the generated plan, grouped by day.
     * A slot with a meal already moved to the diary is never replaced, so its entries are always kept.
     *
     * @param currentUser       the owner of the schedule
     * @param dateFrom          the first day of the plan
     * @param dateTo            the last day of the plan
     * @param targetSlots       the slots included in the plan
     * @param overwriteExisting whether the plan replaces the entries of these slots
     * @return the entries that are kept, by date
     */
    private Map<LocalDate, List<ScheduledMeal>> loadKeptEntries(
            User currentUser,
            LocalDate dateFrom,
            LocalDate dateTo,
            List<MealTypeEnum> targetSlots,
            boolean overwriteExisting) {
        List<ScheduledMeal> plannedEntries = scheduledMealRepository
                .findByUserIdAndScheduledDateBetweenOrderByScheduledDateAscCreatedAtAsc(
                        currentUser.getId(),
                        dateFrom,
                        dateTo
                )
                .stream()
                .filter(entry -> !entry.isAddedInDiary())
                .collect(Collectors.toList());
        Set<SlotKey> eatenSlots = plannedEntries.stream()
                .filter(ScheduledMeal::isEaten)
                .map(entry -> new SlotKey(entry.getScheduledDate(), entry.getMealType()))
                .collect(Collectors.toSet());

        return plannedEntries.stream()
                .filter(entry -> !overwriteExisting
                        || !targetSlots.contains(entry.getMealType())
                        || eatenSlots.contains(new SlotKey(entry.getScheduledDate(), entry.getMealType())))
                .collect(Collectors.groupingBy(ScheduledMeal::getScheduledDate));
    }

    /** Returns the slots of the plan that have no kept entry on a given day. */
    private List<MealTypeEnum> findEmptySlots(List<MealTypeEnum> targetSlots, List<ScheduledMeal> keptEntries) {
        Set<MealTypeEnum> filledSlots = keptEntries.stream()
                .map(ScheduledMeal::getMealType)
                .collect(Collectors.toSet());
        return targetSlots.stream()
                .filter(slot -> !filledSlots.contains(slot))
                .collect(Collectors.toList());
    }

    /** Adds up the nutritional values of the kept entries and collects their meals and leading ingredients. */
    private KeptDaySummary summarizeKeptEntries(List<ScheduledMeal> entries) {
        double calories = 0.0;
        double protein = 0.0;
        double fats = 0.0;
        double carbs = 0.0;
        Set<MealTypeEnum> slots = EnumSet.noneOf(MealTypeEnum.class);
        Set<UUID> mealIds = new HashSet<>();
        Set<UUID> leadingIds = new HashSet<>();

        for (ScheduledMeal entry : entries) {
            MacroSummary macros = calculateScheduledEntryMacros(entry);
            calories += macros.calories();
            protein += macros.protein();
            fats += macros.fats();
            carbs += macros.carbs();
            slots.add(entry.getMealType());

            if (entry.getMeal() != null) {
                mealIds.add(entry.getMeal().getId());
                Ingredient leading = resolveEffectiveLeadingIngredient(entry.getMeal());
                if (leading != null) {
                    leadingIds.add(leading.getId());
                }
            } else if (entry.getIngredient() != null) {
                leadingIds.add(entry.getIngredient().getId());
            }
        }
        return new KeptDaySummary(entries, new MacroSummary(calories, protein, fats, carbs), slots, mealIds, leadingIds);
    }

    /**
     * Divides what is left of the daily targets between the empty slots of a day.
     * No target falls below {@link #MIN_SLOT_TARGET_SHARE} of the usual target of the slot.
     *
     * @param dailyTargets the targets for the whole day
     * @param kept         the entries that stay in the schedule on that day
     * @param emptySlots   the slots to fill
     * @return the calorie and macronutrient targets by slot
     */
    private Map<MealTypeEnum, MacroSummary> computeEmptySlotTargets(
            MacroSummary dailyTargets,
            KeptDaySummary kept,
            List<MealTypeEnum> emptySlots) {
        if (kept.entries().isEmpty()) {
            return distributeTargetsAcrossSlots(dailyTargets, emptySlots);
        }

        List<MealTypeEnum> allSlots = new ArrayList<>(kept.slots());
        allSlots.addAll(emptySlots);
        Map<MealTypeEnum, MacroSummary> usualTargets = distributeTargetsAcrossSlots(dailyTargets, allSlots);
        MacroSummary remaining = new MacroSummary(
                dailyTargets.calories() - kept.macros().calories(),
                dailyTargets.protein() - kept.macros().protein(),
                dailyTargets.fats() - kept.macros().fats(),
                dailyTargets.carbs() - kept.macros().carbs()
        );

        Map<MealTypeEnum, MacroSummary> result = distributeTargetsAcrossSlots(remaining, emptySlots);
        result.replaceAll((slot, target) -> {
            MacroSummary usual = usualTargets.get(slot);
            return new MacroSummary(
                    Math.max(target.calories(), usual.calories() * MIN_SLOT_TARGET_SHARE),
                    Math.max(target.protein(), usual.protein() * MIN_SLOT_TARGET_SHARE),
                    Math.max(target.fats(), usual.fats() * MIN_SLOT_TARGET_SHARE),
                    Math.max(target.carbs(), usual.carbs() * MIN_SLOT_TARGET_SHARE)
            );
        });
        return result;
    }

    /**
     * Removes from a slot pool the meals that would repeat a kept meal or its leading ingredient.
     * If nothing is left, first the leading ingredient and then the meal is allowed to repeat.
     */
    private List<Meal> withoutKeptMeals(
            List<Meal> slotPool,
            KeptDaySummary kept,
            Map<UUID, Ingredient> leadingByMealId) {
        List<Meal> otherMeals = slotPool.stream()
                .filter(meal -> !kept.mealIds().contains(meal.getId()))
                .collect(Collectors.toList());
        List<Meal> otherLeading = otherMeals.stream()
                .filter(meal -> {
                    Ingredient leading = leadingByMealId.get(meal.getId());
                    return leading == null || !kept.leadingIngredientIds().contains(leading.getId());
                })
                .collect(Collectors.toList());

        if (!otherLeading.isEmpty()) {
            return otherLeading;
        }
        return otherMeals.isEmpty() ? slotPool : otherMeals;
    }

    /**
     * Returns the recency history extended with the kept meals of later days of the plan,
     * so a meal planned for tomorrow is not suggested today.
     */
    private Map<UUID, LocalDate> withKeptMealsOfLaterDays(
            Map<UUID, LocalDate> lastScheduledByMealId,
            Map<LocalDate, List<ScheduledMeal>> keptEntriesByDate,
            LocalDate currentDate) {
        Map<UUID, LocalDate> result = new HashMap<>(lastScheduledByMealId);
        keptEntriesByDate.forEach((date, entries) -> {
            if (date.isAfter(currentDate)) {
                entries.stream()
                        .filter(entry -> entry.getMeal() != null)
                        .forEach(entry -> mergeNearbyMeal(result, entry.getMeal().getId(), date, currentDate));
            }
        });
        return result;
    }

    /** Subtracts the products needed for the kept entries of a day from the simulated stock. */
    private void consumeKeptEntries(List<ScheduledMeal> entries, Map<UUID, PantryStockInfo> simulatedPantry) {
        PantryReservation.reservedGrams(entries).forEach((ingredientId, grams) -> {
            PantryStockInfo stock = simulatedPantry.get(ingredientId);
            if (stock != null) {
                stock.remainingGrams = Math.max(0.0, stock.remainingGrams - grams);
            }
        });
    }

    /**
     * Saves an approved plan to the user's schedule.
     * Slots that are already filled are skipped or, if the user chose so, replaced.
     * Slots with a meal already moved to the diary are always skipped, so the diary does not change.
     * Replaced entries give their servings back to the batch and their products back to the pantry.
     * Entries added directly in the diary are not affected.
     *
     * @param request     the meals to save and the overwrite setting
     * @param currentUser the currently authenticated user
     * @return the saved entries with the number of replaced and skipped ones
     * @throws IllegalArgumentException  if the plan is empty
     * @throws ResourceNotFoundException if a meal does not exist or is not available to the user
     */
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
                if (!overwriteExisting || existingInSlot.stream().anyMatch(ScheduledMeal::isEaten)) {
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
            entriesToDelete.forEach(scheduledMealService::releaseResources);
            scheduledMealRepository.deleteAll(entriesToDelete);
            scheduledMealRepository.flush();
            entriesToDelete.stream()
                    .map(ScheduledMeal::getBatch)
                    .filter(Objects::nonNull)
                    .distinct()
                    .forEach(batch -> scheduledMealService.refreshPrepDay(batch, currentUser));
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

    /**
     * Recommends meals for a single slot, or replacements for a meal that is already planned.
     * The suggestions are matched to the calories remaining on that day and to the pantry stock
     * that is not needed for other meals planned up to that day.
     * Meals and leading ingredients already used on that day are avoided if possible.
     *
     * @param request     the date, slot and recommendation settings
     * @param currentUser the currently authenticated user
     * @return the best matching meals, starting with the highest score, with possible warnings
     * @throws ResourceNotFoundException if the entry to replace does not exist or belongs to another user
     * @throws IllegalArgumentException  if no meals meet the requirements
     */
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
                ? loadFreePantryStock(currentUser, date, replaceId, List.of())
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

    /** Keeps only the meals from the selected source: all, own, favorites, or own and favorites. */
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

    /**
     * Chooses the number of servings that best matches the calorie target of a slot.
     * The result is rounded up when gaining weight and down when losing it, and kept within the allowed limits.
     * Without automatic scaling the fixed number of servings is used.
     *
     * @param baseSingleServingMacros the nutritional values of one serving
     * @param slotTargetCalories      the calorie target of the slot
     * @param goal                    the user's dietetic goal
     * @param autoScale               whether servings should be scaled automatically
     * @param fixedServings           the number of servings used without scaling
     * @return the number of servings, rounded to one decimal place
     */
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

    /** Returns the goal from the profile, or weight maintenance if there is no profile. */
    private DieteticGoalEnum resolveDieteticGoal(Optional<DieteticProfile> profileOpt) {
        return profileOpt
                .map(DieteticProfile::getDieteticGoal)
                .orElse(DieteticGoalEnum.MAINTAIN);
    }

    /** Multiplies the nutritional values of one serving by the number of servings. */
    private MacroSummary scaleMacros(MacroSummary baseMacros, double servings) {
        return new MacroSummary(
                baseMacros.calories() * servings,
                baseMacros.protein() * servings,
                baseMacros.fats() * servings,
                baseMacros.carbs() * servings
        );
    }

    /**
     * Lists the ingredients of a meal with weights scaled to the planned servings.
     * An ingredient that appears in the recipe more than once is added up.
     */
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

    /**
     * Calculates the target of a single slot from what is left of the daily targets.
     * The remaining amount is divided between this slot and the other slots not filled yet.
     * If the user gave their own calorie target, it is used instead.
     *
     * @param slotType               the slot for which a meal is recommended
     * @param dailyTargets           the targets for the whole day
     * @param remainingDaily         the part of the daily targets not covered yet
     * @param preferredSlots         the meals of the day the user usually eats
     * @param filledSlotsToday       the slots that already have a meal
     * @param targetCaloriesOverride the calorie target given by the user, or null
     * @return the calorie and macronutrient target of the slot
     */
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

    /** Calculates the calories and macronutrients of an entry that is already in the schedule. */
    private MacroSummary calculateScheduledEntryMacros(ScheduledMeal entry) {
        if (entry.getMeal() != null) {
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

    /** Converts a scored candidate to the response DTO. */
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

    /** Removes the meals that contain an ingredient or tag excluded by the user. */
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

    /** Checks whether a meal contains an excluded ingredient, including its leading ingredient. */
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

    /** Checks whether a meal has an excluded tag. */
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

    /**
     * Determines from its tags for which meals of the day a meal is suitable.
     * An empty result means that the meal has no such tags and fits any slot.
     */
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

    /**
     * Selects the meals suitable for each slot. If none match, all eligible meals are used
     * and a warning is added.
     */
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
            mergeNearbyMeal(lastScheduledByMealId, context.getMealId(), context.getDate(), targetDate);
        }
    }

    /** Adds one meal to the recency history, counting its distance from the target date in either direction. */
    private void mergeNearbyMeal(
            Map<UUID, LocalDate> lastScheduledByMealId,
            UUID mealId,
            LocalDate mealDate,
            LocalDate targetDate) {
        long distance = Math.abs(ChronoUnit.DAYS.between(mealDate, targetDate));
        LocalDate equivalentDate = targetDate.minusDays(Math.max(distance, 1));
        lastScheduledByMealId.merge(
                mealId,
                equivalentDate,
                (existing, candidate) -> candidate.isAfter(existing) ? candidate : existing
        );
    }

    /** Determines which meals of the day to plan: from the request, the profile or the default list, in that order. */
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

    /** Returns the daily targets from the profile, or default ones with a warning if there is no profile. */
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

    /** Divides the given targets between slots in proportion to {@link #DEFAULT_SLOT_WEIGHTS}. */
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

    /**
     * Scores a meal for a given slot. The total is the sum of points for matching the nutritional targets,
     * using products from the pantry and not repeating recently planned meals.
     *
     * @param meal                  the meal to score
     * @param slotType              the slot for which the meal is considered
     * @param servings              the planned number of servings
     * @param mealMacros            the nutritional values for these servings
     * @param leadingIngredient     the leading ingredient of the meal, or null
     * @param slotTarget            the nutritional target of the slot
     * @param simulatedPantry       the pantry stock still available
     * @param prioritizePantry      whether pantry products should affect the score
     * @param lastScheduledByMealId the dates when meals were last planned
     * @param currentDate           the day being planned
     * @return the meal with its partial and total scores
     */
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

    /**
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

    /**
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

    /**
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

    /**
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

    /**
     * Finds the best set of meals for one day by checking all combinations of the top candidates.
     *
     * @param topKPerSlot      the best candidates for each slot
     * @param kept             the entries that stay in the schedule on that day and count towards its totals
     * @param dailyTargets     the targets for the whole day
     * @param goal             the user's dietetic goal
     * @param calorieTolerance the allowed deviation from the calorie target, as a fraction
     * @param pantry           the pantry stock available on that day
     * @param date             the day being planned, used in warnings
     * @param warnings         the list to which warnings are added
     * @return the chosen meals with their total score
     */
    private DaySelectionResult findBestDayCombination(
            List<List<ScoredCandidate>> topKPerSlot,
            KeptDaySummary kept,
            MacroSummary dailyTargets,
            DieteticGoalEnum goal,
            double calorieTolerance,
            Map<UUID, PantryStockInfo> pantry,
            LocalDate date,
            List<String> warnings) {

        if (topKPerSlot.isEmpty()) {
            return new DaySelectionResult(List.of(), 0.0);
        }

        double dailyTargetCalories = dailyTargets.calories();
        double toleranceBelow = goal == DieteticGoalEnum.GAIN_WEIGHT
                ? Math.min(calorieTolerance, GOAL_OPPOSITE_SIDE_TOLERANCE)
                : calorieTolerance;
        double toleranceAbove = goal == DieteticGoalEnum.LOSE_WEIGHT
                ? Math.min(calorieTolerance, GOAL_OPPOSITE_SIDE_TOLERANCE)
                : calorieTolerance;
        double minCalories = dailyTargetCalories * (1.0 - toleranceBelow);
        double maxCalories = dailyTargetCalories * (1.0 + toleranceAbove);

        CombinationSearchState state = new CombinationSearchState(
                dailyTargets,
                kept.macros(),
                goal,
                minCalories,
                maxCalories,
                pantry
        );
        searchCombinationsRecursive(
                0,
                topKPerSlot,
                new ArrayList<>(),
                new HashSet<>(kept.mealIds()),
                new HashSet<>(kept.leadingIngredientIds()),
                0.0,
                kept.macros().calories(),
                true,
                true,
                state
        );

        DaySelectionResult best = pickBestResult(state, calorieTolerance, date, warnings);
        return new DaySelectionResult(applySharedPantry(best.chosenCandidates(), pantry), best.totalScore());
    }

    /**
     * Chooses the result that meets the most conditions and adds a warning if any of them was relaxed.
     * The calorie tolerance is given up first, then different leading ingredients, and finally different meals.
     */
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

    /**
     * Builds every combination of candidates slot by slot and remembers the best ones in the search state.
     *
     * @param slotIndex        the slot currently being filled
     * @param topKPerSlot      the best candidates for each slot
     * @param currentCombo     the candidates chosen so far
     * @param usedMealIds      the meals already used in the combination
     * @param usedLeadingIds   the leading ingredients already used in the combination
     * @param currentScore     the sum of scores so far
     * @param currentCalories  the sum of calories so far, including the entries that stay in the schedule
     * @param allUniqueMeals   whether no meal has been repeated so far
     * @param allUniqueLeading whether no leading ingredient has been repeated so far
     * @param state            the best results found so far
     */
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
            double balancedScore = currentScore - dayMacroPenalty(currentCombo, state.keptMacros, state.targetMacros)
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

    /**
     * Loads the non-expired stock of the user's pantry, converted to grams and grouped by ingredient.
     * Amounts needed for meals planned from today to the given day and for the unsaved preview are left out.
     * A preview meal takes the place of the saved entries from the same slot, so a slot is never counted twice.
     *
     * @param currentUser     the owner of the pantry
     * @param lastReservedDay the last day whose planned meals reserve their ingredients
     * @param replacedEntryId ID of the entry being replaced, which reserves nothing, or null
     * @param previewEntries  the meals placed on other days of the unsaved preview
     * @return the free stock by ingredient ID
     */
    private Map<UUID, PantryStockInfo> loadFreePantryStock(
            User currentUser,
            LocalDate lastReservedDay,
            UUID replacedEntryId,
            List<ScheduledMeal> previewEntries) {
        Optional<Pantry> pantryOpt = pantryRepository.findByUserId(currentUser.getId());
        if (pantryOpt.isEmpty()) {
            return new HashMap<>();
        }

        LocalDate today = LocalDate.now();
        List<PantryItem> items = pantryItemRepository.findAllByPantryIdOrderByExpirationDate(pantryOpt.get().getId())
                .stream()
                .filter(pi -> pi.getIngredient() != null)
                .filter(pi -> pi.getExpirationDate() == null || !pi.getExpirationDate().isBefore(today))
                .collect(Collectors.toList());

        List<ScheduledMeal> plannedEntries = new ArrayList<>(previewEntries);
        if (!items.isEmpty() && !lastReservedDay.isBefore(today)) {
            Set<SlotKey> previewSlots = previewEntries.stream()
                    .map(entry -> new SlotKey(entry.getScheduledDate(), entry.getMealType()))
                    .collect(Collectors.toSet());
            scheduledMealRepository
                    .findByUserIdAndScheduledDateBetweenOrderByScheduledDateAscCreatedAtAsc(
                            currentUser.getId(),
                            today,
                            lastReservedDay
                    )
                    .stream()
                    .filter(entry -> replacedEntryId == null || !entry.getId().equals(replacedEntryId))
                    .filter(entry -> !previewSlots.contains(
                            new SlotKey(entry.getScheduledDate(), entry.getMealType())))
                    .forEach(plannedEntries::add);
        }
        items = PantryReservation.freeItems(items, plannedEntries);

        Map<UUID, PantryStockInfo> stockMap = new HashMap<>();
        for (PantryItem pi : items) {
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

    /**
     * Turns the meals from the other days of the unsaved preview into schedule entries that are never saved,
     * so their ingredients can be reserved in the same way as those of planned meals.
     * Meals without servings and meals that are no longer available are left out.
     */
    private List<ScheduledMeal> buildPreviewEntries(
            List<MealPlanGenerateRequest.PlannedMealContext> contextMeals,
            List<Meal> availableMeals) {
        if (contextMeals == null || contextMeals.isEmpty()) {
            return List.of();
        }
        Map<UUID, Meal> mealsById = availableMeals.stream()
                .collect(Collectors.toMap(Meal::getId, m -> m, (a, b) -> a));

        List<ScheduledMeal> entries = new ArrayList<>();
        for (MealPlanGenerateRequest.PlannedMealContext context : contextMeals) {
            if (context == null || context.getServings() == null || !mealsById.containsKey(context.getMealId())) {
                continue;
            }
            ScheduledMeal entry = new ScheduledMeal();
            entry.setMeal(mealsById.get(context.getMealId()));
            entry.setScheduledDate(context.getDate());
            entry.setMealType(context.getMealType());
            entry.setServings(context.getServings());
            entries.add(entry);
        }
        return entries;
    }

    /** Subtracts the ingredients of a chosen meal from the simulated stock. The real pantry is not changed. */
    private void consumeSimulatedPantry(ScoredCandidate chosen, Map<UUID, PantryStockInfo> simulatedPantry) {
        for (PantryNeed need : chosen.pantryNeeds()) {
            PantryStockInfo stock = simulatedPantry.get(need.ingredientId());
            if (stock != null && stock.remainingGrams > 0) {
                stock.remainingGrams = Math.max(0.0, stock.remainingGrams - need.grams());
            }
        }
    }

    /** Finds when meals were last scheduled in the {@value #RECENCY_LOOKBACK_DAYS} days before the given date. */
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

    /** Returns the leading ingredient of a meal, or the heaviest one if none was selected. */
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

    /** Calculates the calories and macronutrients of a meal for the planned number of servings. */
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
     * The total includes the entries that stay in the schedule. Each macro adds its relative deviation, weighted by direction (excess or deficit).
     */
    private double dayMacroPenalty(List<ScoredCandidate> combo, MacroSummary keptMacros, MacroSummary targets) {
        double protein = keptMacros.protein();
        double fats = keptMacros.fats();
        double carbs = keptMacros.carbs();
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

    /** Calculates the relative deviation from the target, weighted differently for an excess and a deficit. */
    private double directionalDeviation(double actual, double target, double excessWeight, double deficitWeight) {
        if (target <= 0) {
            return 0.0;
        }
        double relative = (actual - target) / target;
        return relative > 0 ? relative * excessWeight : -relative * deficitWeight;
    }

    /** Rates how close a value is to the target, from 0 (far away) to 1 (equal). */
    private double closenessRatio(double actual, double target) {
        if (target <= 0) {
            return 1.0;
        }
        return Math.max(0.0, 1.0 - Math.abs(actual - target) / target);
    }

    /** Returns the given value, or 0 when it is null, so missing nutrition data does not break calculations. */
    private double safeDouble(Double value) {
        return value != null ? value : 0.0;
    }

    /** Rounds a value to one decimal place. */
    private double round1(double value) {
        return Math.round(value * 10.0) / 10.0;
    }

    /**
     * Identifies a slot of the schedule.
     *
     * @param date     the day
     * @param mealType the meal of the day
     */
    private record SlotKey(LocalDate date, MealTypeEnum mealType) {
    }

    /**
     * Calories and macronutrients of a meal, slot or whole day.
     *
     * @param calories energy in kcal
     * @param protein  protein in grams
     * @param fats     fats in grams
     * @param carbs    carbohydrates in grams
     */
    private record MacroSummary(double calories, double protein, double fats, double carbs) {
    }

    /**
     * Entries that stay in the schedule on one day, next to the generated meals.
     *
     * @param entries              the kept entries
     * @param macros               the sum of their nutritional values
     * @param slots                the slots they fill
     * @param mealIds              IDs of their meals
     * @param leadingIngredientIds IDs of their leading ingredients
     */
    private record KeptDaySummary(
            List<ScheduledMeal> entries,
            MacroSummary macros,
            Set<MealTypeEnum> slots,
            Set<UUID> mealIds,
            Set<UUID> leadingIngredientIds
    ) {
    }

    /**
     * A meal considered for a slot, together with its scores.
     *
     * @param meal                     the considered meal
     * @param slotType                 the slot for which it is considered
     * @param servings                 the planned number of servings
     * @param macros                   the nutritional values for these servings
     * @param leadingIngredient        the leading ingredient, or null
     * @param totalScore               the sum of all partial scores
     * @param nutritionScore           points for matching the nutritional targets
     * @param pantryScore              points for using products from the pantry
     * @param recencyScore             points for not being planned recently
     * @param matchedPantryIngredients names of ingredients fully covered by the pantry
     * @param expiringSoonIngredients  names of fully covered ingredients that expire soon
     * @param pantryNeeds              the amounts of ingredients the meal needs
     */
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

    /**
     * Amount of one ingredient needed by a meal.
     *
     * @param ingredientId the ID of the ingredient
     * @param name         the name of the ingredient
     * @param grams        the needed amount in grams
     */
    private record PantryNeed(UUID ingredientId, String name, double grams) {
    }

    /**
     * Result of comparing a meal with the pantry stock.
     *
     * @param score        the points received
     * @param matched      names of ingredients fully covered by the pantry
     * @param expiringSoon names of fully covered ingredients that expire soon
     */
    private record PantryOutcome(double score, List<String> matched, List<String> expiringSoon) {
    }

    /**
     * Meals chosen for one day.
     *
     * @param chosenCandidates the chosen meals in slot order
     * @param totalScore       the sum of their scores
     */
    private record DaySelectionResult(List<ScoredCandidate> chosenCandidates, double totalScore) {
    }

    /** Adds up the weight of an ingredient that appears in a recipe more than once. */
    private static class ScaledIngredientAccumulator {
        /** ID of the ingredient. */
        final UUID ingredientId;

        /** Main name of the ingredient. */
        final String ingredientName;

        /** English name of the ingredient. */
        final String ingredientNameEn;

        /** Total weight in grams. */
        double weightG = 0.0;

        /** Creates an accumulator with zero weight for the given ingredient. */
        ScaledIngredientAccumulator(UUID ingredientId, String ingredientName, String ingredientNameEn) {
            this.ingredientId = ingredientId;
            this.ingredientName = ingredientName;
            this.ingredientNameEn = ingredientNameEn;
        }
    }

    /** Stock of one ingredient during plan generation. */
    private static class PantryStockInfo {
        /** Grams that are still available. */
        double remainingGrams = 0.0;

        /** Whether there is stock in a unit with no known weight (e.g. pieces of a product without a piece weight). */
        boolean hasUnknownWeight = false;

        /** Days until the earliest expiration date, or null if no date is set. */
        Long minDaysUntilExpiration = null;

        /** Checks whether there is any stock left. */
        boolean isAvailable() {
            return remainingGrams > 0.0 || hasUnknownWeight;
        }
    }

    /**
     * Requirements for a day and the best combinations found during the search.
     * Separate results are kept for increasingly relaxed conditions, so there is always a plan to return.
     */
    private static class CombinationSearchState {
        /** Calorie target for the day. */
        final double targetCalories;

        /** All nutritional targets for the day. */
        final MacroSummary targetMacros;

        /** Nutritional values of the entries that stay in the schedule on that day. */
        final MacroSummary keptMacros;

        /** Dietetic goal of the user. */
        final DieteticGoalEnum goal;

        /** Lowest accepted number of calories. */
        final double minCalories;

        /** Highest accepted number of calories. */
        final double maxCalories;

        /** Pantry stock available on that day. */
        final Map<UUID, PantryStockInfo> pantry;

        /** Best day that meets all conditions. */
        DaySelectionResult bestStrict;

        /** Score used to compare results that meet all conditions. */
        double bestStrictScore = Double.NEGATIVE_INFINITY;

        /** Best day with different meals and leading ingredients, regardless of the calorie tolerance. */
        DaySelectionResult bestRelaxedCalories;

        /** Score used to compare results outside the calorie tolerance. */
        double bestRelaxedCaloriesScore = Double.NEGATIVE_INFINITY;

        /** Best day with different meals, in which leading ingredients may repeat. */
        DaySelectionResult bestUniqueMeals;

        /** Score used to compare results with repeated leading ingredients. */
        double bestUniqueMealsScore = Double.NEGATIVE_INFINITY;

        /** Best day without any conditions. */
        DaySelectionResult bestAny;

        /** Score used to compare results without any conditions. */
        double bestAnyScore = Double.NEGATIVE_INFINITY;

        /** Creates an empty search state for the given targets and limits. */
        CombinationSearchState(
                MacroSummary targetMacros,
                MacroSummary keptMacros,
                DieteticGoalEnum goal,
                double minCalories,
                double maxCalories,
                Map<UUID, PantryStockInfo> pantry) {
            this.targetCalories = targetMacros.calories();
            this.targetMacros = targetMacros;
            this.keptMacros = keptMacros;
            this.goal = goal;
            this.minCalories = minCalories;
            this.maxCalories = maxCalories;
            this.pantry = pantry;
        }
    }
}