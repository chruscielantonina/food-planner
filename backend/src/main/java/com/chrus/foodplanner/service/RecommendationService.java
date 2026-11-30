package com.chrus.foodplanner.service;

import com.chrus.foodplanner.dto.GeneratedDayPlanResponse;
import com.chrus.foodplanner.dto.GeneratedMealSlotResponse;
import com.chrus.foodplanner.dto.GeneratedPlanResponse;
import com.chrus.foodplanner.dto.MealPlanGenerateRequest;
import com.chrus.foodplanner.model.*;
import com.chrus.foodplanner.model.enums.MealTypeEnum;
import com.chrus.foodplanner.repository.*;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDate;
import java.time.temporal.ChronoUnit;
import java.util.*;
import java.util.stream.Collectors;

/**
 * Service responsible for generating automatic meal plan previews using a 6-step recommendation pipeline:
 * 1) Hard filtering of meals containing excluded user ingredients or tags, and slot matching via meal-type tags.
 * 2) Splitting daily calorie and macronutrient targets from the user's dietetic profile across meal slots.
 * 3) Scoring candidate meals by nutrition fit, Zero Waste pantry usage (prioritizing expiring items), and recency.
 * 4) Retaining the Top-K highest-scoring candidates per meal slot.
 * 5) Searching daily combinations to maximize total score while enforcing distinct leading ingredients and calorie tolerance.
 * 6) Iterating day by day while updating recency history and simulated pantry consumption so subsequent days remain varied.
 */
@Service
@RequiredArgsConstructor
public class RecommendationService {

    private static final int MAX_PLAN_DAYS = 14;
    private static final int TOP_K_PER_SLOT = 6;
    private static final int RECENCY_LOOKBACK_DAYS = 7;
    private static final double RECENCY_FULL_RECOVERY_DAYS = 7.0;
    private static final long EXPIRING_SOON_DAYS = 3;
    private static final long EXPIRING_WEEK_DAYS = 7;

    private static final double MAX_CALORIE_SCORE = 30.0;
    private static final double MAX_MACRO_SCORE = 20.0;
    private static final double MAX_PANTRY_COVERAGE_SCORE = 15.0;
    private static final double MAX_PANTRY_URGENCY_SCORE = 15.0;
    private static final double MAX_RECENCY_SCORE = 20.0;

    private static final String GRAM_UNIT = "g";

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
    private final PantryRepository pantryRepository;
    private final PantryItemRepository pantryItemRepository;
    private final ScheduledMealRepository scheduledMealRepository;

    /**
     * Generates a non-persistent meal plan preview for the requested date range, respecting user
     * exclusions, meal-type tags, dietetic profile targets, Zero Waste pantry priorities, and daily
     * leading-ingredient uniqueness.
     *
     * @param request     the validated generation request containing date range, optional slots, and tuning flags
     * @param currentUser the currently authenticated user
     * @return a {@link GeneratedPlanResponse} containing daily meal combinations, scores, totals, and warnings
     * @throws IllegalArgumentException if the date range is invalid, exceeds {@value #MAX_PLAN_DAYS} days,
     *                                  or no eligible meals remain after hard exclusion filtering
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

        // Step 1: Hard filtering by excluded ingredients and tags
        List<Meal> availableMeals = mealRepository.findAllAvailableForUser(currentUser);
        if (availableMeals.isEmpty()) {
            throw new IllegalArgumentException("No available meals found to generate a plan.");
        }

        List<Meal> eligibleMeals = filterExcludedMeals(availableMeals, currentUser);
        if (eligibleMeals.isEmpty()) {
            throw new IllegalArgumentException("No eligible meals remain after applying user exclusions.");
        }

        // Step 2: Load daily targets and meal slots from DieteticProfile
        Optional<DieteticProfile> profileOpt = dieteticProfileRepository.findByUserId(currentUser.getId());
        List<MealTypeEnum> targetSlots = resolveMealTypes(request.getMealTypes(), profileOpt);
        MacroSummary dailyTargets = resolveDailyTargets(profileOpt, warnings);
        Map<MealTypeEnum, MacroSummary> slotTargets = distributeTargetsAcrossSlots(dailyTargets, targetSlots);

        double servingsPerMeal = request.getServingsPerMeal() != null ? request.getServingsPerMeal() : 1.0;
        boolean prioritizePantry = !Boolean.FALSE.equals(request.getPrioritizePantry());
        double calorieTolerance = (request.getCalorieTolerancePercent() != null
                ? request.getCalorieTolerancePercent()
                : 15) / 100.0;

        // Precompute macros, effective leading ingredient, and allowed meal types from tags
        Map<UUID, MacroSummary> macrosByMealId = new HashMap<>();
        Map<UUID, Ingredient> leadingByMealId = new HashMap<>();
        Map<UUID, Set<MealTypeEnum>> allowedSlotsByMealId = new HashMap<>();
        for (Meal meal : eligibleMeals) {
            macrosByMealId.put(meal.getId(), calculateScaledMacros(meal, servingsPerMeal));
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

        // Load non-expired pantry snapshot (working copy updated across simulated days)
        Map<UUID, PantryStockInfo> simulatedPantry = prioritizePantry
                ? loadActivePantryStock(currentUser)
                : new HashMap<>();

        // Load recent schedule history (past 7 days) so meals eaten recently start with lower recency scores
        Map<UUID, LocalDate> lastScheduledByMealId = loadRecentMealHistory(currentUser, dateFrom);

        List<GeneratedDayPlanResponse> generatedDays = new ArrayList<>();

        // Step 6: Build days sequentially, updating recency history and simulated pantry stock after each day
        for (LocalDate currentDate = dateFrom; !currentDate.isAfter(dateTo); currentDate = currentDate.plusDays(1)) {
            // Steps 3 & 4: Score eligible meals per slot and keep Top-K
            List<List<ScoredCandidate>> topKPerSlot = new ArrayList<>();
            for (MealTypeEnum slotType : targetSlots) {
                MacroSummary slotTarget = slotTargets.get(slotType);
                List<Meal> slotPool = eligibleMealsBySlot.get(slotType);
                List<ScoredCandidate> scoredForSlot = new ArrayList<>();

                for (Meal meal : slotPool) {
                    ScoredCandidate candidate = scoreCandidate(
                            meal,
                            slotType,
                            macrosByMealId.get(meal.getId()),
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
                    dailyTargets.calories(),
                    calorieTolerance,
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
                Ingredient leading = chosen.leadingIngredient();

                dayCalories += m.calories();
                dayProtein += m.protein();
                dayFats += m.fats();
                dayCarbs += m.carbs();

                // Update recency map and simulated pantry stock for subsequent days
                lastScheduledByMealId.put(meal.getId(), currentDate);
                if (prioritizePantry && !simulatedPantry.isEmpty()) {
                    consumeSimulatedPantry(meal, servingsPerMeal, simulatedPantry);
                }

                slotResponses.add(GeneratedMealSlotResponse.builder()
                        .mealType(chosen.slotType())
                        .mealId(meal.getId())
                        .mealName(meal.getName())
                        .servings(servingsPerMeal)
                        .leadingIngredientId(leading != null ? leading.getId() : null)
                        .leadingIngredientName(leading != null ? leading.getName() : null)
                        .calories(round1(m.calories()))
                        .protein(round1(m.protein()))
                        .fats(round1(m.fats()))
                        .carbs(round1(m.carbs()))
                        .totalScore(round1(chosen.totalScore()))
                        .nutritionScore(round1(chosen.nutritionScore()))
                        .pantryScore(round1(chosen.pantryScore()))
                        .recencyScore(round1(chosen.recencyScore()))
                        .matchedPantryIngredients(chosen.matchedPantryIngredients())
                        .expiringSoonIngredients(chosen.expiringSoonIngredients())
                        .build());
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

    /*
     * Step 1: Removes any meal containing at least one ingredient or tag listed in the user's exclusions.
     */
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

    /*
     * Extracts meal-type slots from a meal's assigned tags (e.g., "Śniadanie", "Obiad", "Kolacja").
     * Returns an empty set when no meal-type tags are present, meaning the meal is allowed in any slot.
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

    /*
     * Builds the pool of eligible meals for each requested meal slot based on meal-type tags.
     * Meals with explicit meal-type tags are restricted to those slots, while meals without any
     * meal-type tags remain universal. Falls back to all eligible meals if a slot would be empty.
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

    /*
     * Step 2: Resolves meal slots from request -> DieteticProfile preferredMealTypes -> default 3 meals.
     */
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

    /*
     * Step 2: Reads daily calorie and macronutrient targets from DieteticProfile,
     * falling back to sensible defaults with a warning when no profile is configured.
     */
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

    /*
     * Step 2: Splits daily targets across the active meal slots using normalized meal-type weights
     * so all slot targets always sum to 100% of the daily target.
     */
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

    /*
     * Step 3: Computes the weighted score (0-100) for a meal candidate in a specific slot on a given date:
     * - Nutrition fit (up to 50 pts: 30 kcal + 20 macros)
     * - Zero Waste pantry score (up to 30 pts: 15 ingredient coverage + 15 expiration urgency)
     * - Recency score (up to 20 pts based on days since last scheduled occurrence, full recovery after 7 days)
     */
    private ScoredCandidate scoreCandidate(
            Meal meal,
            MealTypeEnum slotType,
            MacroSummary mealMacros,
            Ingredient leadingIngredient,
            MacroSummary slotTarget,
            Map<UUID, PantryStockInfo> simulatedPantry,
            boolean prioritizePantry,
            Map<UUID, LocalDate> lastScheduledByMealId,
            LocalDate currentDate) {

        // 1. Nutrition fit (0..50)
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

        // 2. Zero Waste pantry score (0..30)
        double pantryScore = 0.0;
        List<String> matchedPantry = new ArrayList<>();
        List<String> expiringSoon = new ArrayList<>();

        if (prioritizePantry && !simulatedPantry.isEmpty()
                && meal.getIngredients() != null && !meal.getIngredients().isEmpty()) {
            int totalIngredients = 0;
            int matchedCount = 0;
            double urgencyPoints = 0.0;

            for (MealIngredient mi : meal.getIngredients()) {
                Ingredient ing = mi.getIngredient();
                if (ing == null) {
                    continue;
                }
                totalIngredients++;
                PantryStockInfo stock = simulatedPantry.get(ing.getId());
                if (stock != null && stock.isAvailable()) {
                    matchedCount++;
                    matchedPantry.add(ing.getName());

                    if (stock.minDaysUntilExpiration != null) {
                        if (stock.minDaysUntilExpiration <= EXPIRING_SOON_DAYS) {
                            urgencyPoints += 10.0;
                            expiringSoon.add(ing.getName());
                        } else if (stock.minDaysUntilExpiration <= EXPIRING_WEEK_DAYS) {
                            urgencyPoints += 5.0;
                        }
                    }
                }
            }

            if (totalIngredients > 0) {
                double coverageScore = ((double) matchedCount / totalIngredients) * MAX_PANTRY_COVERAGE_SCORE;
                double cappedUrgency = Math.min(MAX_PANTRY_URGENCY_SCORE, urgencyPoints);
                pantryScore = coverageScore + cappedUrgency;
            }
        }

        // 3. Recency score (0..20)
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
                mealMacros,
                leadingIngredient,
                totalScore,
                nutritionScore,
                pantryScore,
                recencyScore,
                matchedPantry,
                expiringSoon
        );
    }

    /*
     * Step 5: Exhaustively searches combinations across the Top-K candidates per slot to find
     * the highest-scoring combination satisfying all daily constraints (distinct meals, distinct
     * leading ingredients, total calories within tolerance). Uses tiered fallbacks with warnings
     * if the user's meal database is too small to satisfy every hard daily constraint.
     */
    private DaySelectionResult findBestDayCombination(
            List<List<ScoredCandidate>> topKPerSlot,
            double dailyTargetCalories,
            double calorieTolerance,
            LocalDate date,
            List<String> warnings) {

        double minCalories = dailyTargetCalories * (1.0 - calorieTolerance);
        double maxCalories = dailyTargetCalories * (1.0 + calorieTolerance);

        CombinationSearchState state = new CombinationSearchState(dailyTargetCalories, minCalories, maxCalories);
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
            double caloriePenalty = Math.abs(currentCalories - state.targetCalories)
                    / Math.max(state.targetCalories, 1.0) * 50.0;
            double adjustedScore = currentScore - caloriePenalty;

            if (allUniqueMeals && allUniqueLeading && withinCalorieTolerance) {
                if (state.bestStrict == null || currentScore > state.bestStrict.totalScore()) {
                    state.bestStrict = new DaySelectionResult(new ArrayList<>(currentCombo), currentScore);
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

    /*
     * Loads non-expired pantry items grouped by database ingredient ID, tracking total grams
     * (when stored in grams) and the nearest expiration date for Zero Waste urgency scoring.
     */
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
                continue; // Never recommend expired items
            }

            UUID ingId = pi.getIngredient().getId();
            Long daysLeft = pi.getExpirationDate() != null
                    ? ChronoUnit.DAYS.between(today, pi.getExpirationDate())
                    : null;

            PantryStockInfo info = stockMap.computeIfAbsent(ingId, k -> new PantryStockInfo());
            if (GRAM_UNIT.equalsIgnoreCase(pi.getUnit())) {
                info.remainingGrams += pi.getAmount();
            } else {
                info.hasNonGramUnits = true;
            }
            if (daysLeft != null && (info.minDaysUntilExpiration == null || daysLeft < info.minDaysUntilExpiration)) {
                info.minDaysUntilExpiration = daysLeft;
            }
        }
        return stockMap;
    }

    /*
     * Decrements simulated gram stock in the in-memory pantry copy after a meal is picked for a day,
     * so consumed ingredients stop giving Zero Waste bonuses on subsequent days of the same plan.
     */
    private void consumeSimulatedPantry(
            Meal meal,
            double plannedServings,
            Map<UUID, PantryStockInfo> simulatedPantry) {
        if (meal.getIngredients() == null) {
            return;
        }
        int defaultServings = Math.max(1, meal.getDefaultServings());
        double scaleFactor = plannedServings / defaultServings;

        for (MealIngredient mi : meal.getIngredients()) {
            if (mi.getIngredient() == null) {
                continue;
            }
            PantryStockInfo stock = simulatedPantry.get(mi.getIngredient().getId());
            if (stock != null && stock.remainingGrams > 0) {
                stock.remainingGrams = Math.max(0.0, stock.remainingGrams - (mi.getWeightG() * scaleFactor));
            }
        }
    }

    /*
     * Loads the most recent scheduled date for each meal over the past 7 days prior to dateFrom,
     * allowing the recency score to account for meals the user already ate recently.
     */
    private Map<UUID, LocalDate> loadRecentMealHistory(User currentUser, LocalDate dateFrom) {
        LocalDate lookbackStart = dateFrom.minusDays(RECENCY_LOOKBACK_DAYS);
        LocalDate lookbackEnd = dateFrom.minusDays(1);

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

    /*
     * Returns the explicit leading ingredient of a meal, or falls back to the heaviest
     * ingredient by weight when leadingIngredient was not explicitly assigned.
     */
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

    /*
     * Computes calories and macronutrients for a meal scaled to the planned number of servings.
     */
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

    /*
     * Computes a normalized closeness ratio in [0.0, 1.0], returning 1.0 for an exact match
     * and decreasing linearly as actual deviates from target.
     */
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

    private record MacroSummary(double calories, double protein, double fats, double carbs) {
    }

    private record ScoredCandidate(
            Meal meal,
            MealTypeEnum slotType,
            MacroSummary macros,
            Ingredient leadingIngredient,
            double totalScore,
            double nutritionScore,
            double pantryScore,
            double recencyScore,
            List<String> matchedPantryIngredients,
            List<String> expiringSoonIngredients
    ) {
    }

    private record DaySelectionResult(List<ScoredCandidate> chosenCandidates, double totalScore) {
    }

    private static class PantryStockInfo {
        double remainingGrams = 0.0;
        boolean hasNonGramUnits = false;
        Long minDaysUntilExpiration = null;

        boolean isAvailable() {
            return remainingGrams > 0.0 || hasNonGramUnits;
        }
    }

    private static class CombinationSearchState {
        final double targetCalories;
        final double minCalories;
        final double maxCalories;

        DaySelectionResult bestStrict;
        DaySelectionResult bestRelaxedCalories;
        double bestRelaxedCaloriesScore = Double.NEGATIVE_INFINITY;
        DaySelectionResult bestUniqueMeals;
        double bestUniqueMealsScore = Double.NEGATIVE_INFINITY;
        DaySelectionResult bestAny;
        double bestAnyScore = Double.NEGATIVE_INFINITY;

        CombinationSearchState(double targetCalories, double minCalories, double maxCalories) {
            this.targetCalories = targetCalories;
            this.minCalories = minCalories;
            this.maxCalories = maxCalories;
        }
    }
}