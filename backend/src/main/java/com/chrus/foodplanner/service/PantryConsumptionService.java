package com.chrus.foodplanner.service;

import com.chrus.foodplanner.dto.PantryConsumeRequest;
import com.chrus.foodplanner.dto.PantryConsumeResponse;
import com.chrus.foodplanner.dto.PantryConsumptionPreviewRequest;
import com.chrus.foodplanner.dto.PantryConsumptionPreviewResponse;
import com.chrus.foodplanner.dto.PantryItemRequest;
import com.chrus.foodplanner.dto.ScheduledMealIngredientRequest;
import com.chrus.foodplanner.exception.ResourceNotFoundException;
import com.chrus.foodplanner.model.*;
import com.chrus.foodplanner.model.enums.MealTypeEnum;
import com.chrus.foodplanner.repository.*;
import com.chrus.foodplanner.util.EntryIngredients;
import com.chrus.foodplanner.util.UnitConverter;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.temporal.ChronoUnit;
import java.util.*;

/**
 * Service responsible for taking the ingredients of eaten meals out of the home pantry and giving them back
 * when a meal leaves the diary. Stock is used in order of expiration date (products without a date last),
 * and expired products are never used. Amounts kept in other units are converted through grams, and every
 * deduction is recorded, so it can be returned. A meal prep batch is taken out of the pantry once,
 * as a whole, with its cooking-day entry.
 */
@Service
@RequiredArgsConstructor
public class PantryConsumptionService {

    /** Products with at most this many days left are marked as expiring soon. */
    private static final int EXPIRING_SOON_DAYS = 3;

    /** Amounts up to this value are treated as zero, which absorbs rounding errors. */
    private static final double EPSILON = 0.005;

    /** Used to find the schedule entries being eaten. */
    private final ScheduledMealRepository scheduledMealRepository;

    /** Used to find a meal that is about to be added in the diary. */
    private final MealRepository mealRepository;

    /** Used to find ingredients that are about to be added in the diary. */
    private final IngredientRepository ingredientRepository;

    /** Used to find the user's pantry and update its modification date. */
    private final PantryRepository pantryRepository;

    /** Provides access to the products stored in the pantry. */
    private final PantryItemRepository pantryItemRepository;

    /** Stores the record of products taken from the pantry. */
    private final PantryDeductionRepository pantryDeductionRepository;

    /** Adds returned products back to the pantry. */
    private final PantryService pantryService;

    /**
     * Lists the pantry products that the given meals would use up, without changing the pantry.
     * Entries already taken out of the pantry and later portions of a meal prep batch are left out.
     * When several meals need the same product, the stock is shared between them in the given order.
     *
     * @param request     saved schedule entries, or one entry about to be added in the diary
     * @param currentUser the currently authenticated user
     * @return products grouped by meal, with the grams that would be taken
     * @throws IllegalArgumentException  if the data of the entry about to be added is incomplete or invalid
     * @throws ResourceNotFoundException if an entry, meal or ingredient does not exist or is not available
     */
    @Transactional(readOnly = true)
    public PantryConsumptionPreviewResponse preview(PantryConsumptionPreviewRequest request, User currentUser) {
        List<PlannedUse> uses = new ArrayList<>();

        if (request.getScheduledMealIds() != null && !request.getScheduledMealIds().isEmpty()) {
            for (UUID id : request.getScheduledMealIds()) {
                ScheduledMeal entry = findOwnedEntry(id, currentUser);
                if (pantryDeductionRepository.existsByScheduledMealId(entry.getId())) {
                    continue;
                }
                PlannedUse use = PlannedUse.fromEntry(entry);
                if (use != null) {
                    uses.add(use);
                }
            }
        } else {
            uses.add(buildDraftUse(request, currentUser));
        }

        List<PantryItem> usableItems = getUsablePantryItems(currentUser);
        Map<UUID, Double> freeGramsByItem = new HashMap<>();
        for (PantryItem item : usableItems) {
            Double grams = UnitConverter.toGrams(item.getAmount(), item.getUnit(), item.getIngredient());
            freeGramsByItem.put(item.getId(), grams != null ? grams : 0.0);
        }

        LocalDate today = LocalDate.now();
        List<PantryConsumptionPreviewResponse.Group> groups = new ArrayList<>();

        for (PlannedUse use : uses) {
            List<PantryConsumptionPreviewResponse.Item> items = new ArrayList<>();
            List<PantryConsumptionPreviewResponse.Missing> missing = new ArrayList<>();

            for (IngredientNeed need : use.needs().values()) {
                Ingredient ingredient = need.ingredient();
                List<PantryItem> rows = rowsFor(usableItems, ingredient.getId());

                double freeGrams = 0;
                for (PantryItem row : rows) {
                    freeGrams += freeGramsByItem.getOrDefault(row.getId(), 0.0);
                }
                if (freeGrams <= EPSILON) {
                    missing.add(PantryConsumptionPreviewResponse.Missing.builder()
                            .ingredientId(ingredient.getId())
                            .name(ingredient.getName())
                            .nameEn(ingredient.getNameEn())
                            .build());
                    continue;
                }

                double deductGrams = Math.min(need.grams(), freeGrams);
                double left = deductGrams;
                for (PantryItem row : rows) {
                    if (left <= EPSILON) {
                        break;
                    }
                    double free = freeGramsByItem.getOrDefault(row.getId(), 0.0);
                    double take = Math.min(free, left);
                    freeGramsByItem.put(row.getId(), free - take);
                    left -= take;
                }

                items.add(buildPreviewItem(ingredient, need.grams(), deductGrams, rows, today));
            }

            groups.add(PantryConsumptionPreviewResponse.Group.builder()
                    .scheduledMealId(use.scheduledMealId())
                    .name(use.name())
                    .nameEn(use.nameEn())
                    .mealType(use.mealType())
                    .scheduledDate(use.scheduledDate())
                    .servings(use.servings())
                    .unit(use.unit())
                    .batchServings(use.batchServings())
                    .items(items)
                    .missing(missing)
                    .build());
        }

        return PantryConsumptionPreviewResponse.builder().groups(groups).build();
    }

    /**
     * Takes the ingredients of the given diary entries out of the pantry and records every deduction.
     * Entries that were already taken out of the pantry are skipped, so nothing is subtracted twice.
     *
     * @param request     the diary entries and the ingredients the user chose to keep in the pantry
     * @param currentUser the currently authenticated user
     * @return how many ingredients were taken out of the pantry
     * @throws IllegalArgumentException  if an entry is not in the diary yet
     * @throws ResourceNotFoundException if an entry does not exist or belongs to another user
     */
    @Transactional
    public PantryConsumeResponse consume(PantryConsumeRequest request, User currentUser) {
        Set<String> skipped = new HashSet<>();
        if (request.getSkipped() != null) {
            for (PantryConsumeRequest.Skipped s : request.getSkipped()) {
                skipped.add(s.getScheduledMealId() + ":" + s.getIngredientId());
            }
        }

        List<PantryItem> usableItems = new ArrayList<>(getUsablePantryItems(currentUser));
        int deductedCount = 0;

        for (UUID id : request.getScheduledMealIds()) {
            ScheduledMeal entry = findOwnedEntry(id, currentUser);
            if (!entry.isEaten()) {
                throw new IllegalArgumentException("Only meals in the diary can be taken out of the pantry.");
            }
            if (pantryDeductionRepository.existsByScheduledMealId(entry.getId())) {
                continue;
            }
            PlannedUse use = PlannedUse.fromEntry(entry);
            if (use == null) {
                continue;
            }

            for (IngredientNeed need : use.needs().values()) {
                if (skipped.contains(entry.getId() + ":" + need.ingredient().getId())) {
                    continue;
                }
                if (deductIngredient(entry, need, usableItems)) {
                    deductedCount++;
                }
            }
        }

        if (deductedCount > 0) {
            pantryRepository.findByUserId(currentUser.getId()).ifPresent(pantry -> {
                pantry.setUpdatedAt(LocalDateTime.now());
                pantryRepository.save(pantry);
            });
        }

        return PantryConsumeResponse.builder().deductedCount(deductedCount).build();
    }

    /**
     * Gives back to the pantry everything that was taken out for the given entry.
     * Amounts return to a pantry row with the same product, unit and expiration date,
     * or a new row is created when that row no longer exists.
     *
     * @param entry the schedule entry that leaves the diary or is deleted
     */
    @Transactional
    public void restore(ScheduledMeal entry) {
        List<PantryDeduction> deductions = pantryDeductionRepository.findByScheduledMealId(entry.getId());
        if (deductions.isEmpty()) {
            return;
        }
        for (PantryDeduction deduction : deductions) {
            PantryItemRequest itemRequest = new PantryItemRequest();
            itemRequest.setIngredientId(deduction.getIngredient().getId());
            itemRequest.setAmount(deduction.getAmount());
            itemRequest.setUnit(deduction.getUnit());
            itemRequest.setExpirationDate(deduction.getExpirationDate());
            pantryService.addItem(itemRequest, entry.getUser());
        }
        pantryDeductionRepository.deleteAll(deductions);
    }

    /**
     * Takes one ingredient of an entry out of the pantry rows, earliest expiration first.
     * Rows that reach zero are removed.
     *
     * @param entry       the diary entry that uses the ingredient
     * @param need        the ingredient and the grams needed
     * @param usableItems the pantry rows that can be used; rows used up are removed from this list
     * @return true if anything was taken, false otherwise
     */
    private boolean deductIngredient(ScheduledMeal entry, IngredientNeed need, List<PantryItem> usableItems) {
        Ingredient ingredient = need.ingredient();
        double left = need.grams();
        boolean taken = false;

        for (PantryItem row : rowsFor(usableItems, ingredient.getId())) {
            if (left <= EPSILON) {
                break;
            }
            Double rowGrams = UnitConverter.toGrams(row.getAmount(), row.getUnit(), ingredient);
            if (rowGrams == null || rowGrams <= EPSILON) {
                continue;
            }

            double takeGrams = Math.min(rowGrams, left);
            Double takeAmount = UnitConverter.convert(takeGrams, "g", row.getUnit(), ingredient);
            if (takeAmount == null) {
                continue;
            }
            takeAmount = round2(takeAmount);
            boolean usesWholeRow = takeAmount >= row.getAmount() - EPSILON;
            if (usesWholeRow) {
                takeAmount = row.getAmount();
            }
            if (takeAmount <= 0) {
                continue;
            }

            PantryDeduction deduction = new PantryDeduction();
            deduction.setScheduledMeal(entry);
            deduction.setIngredient(ingredient);
            deduction.setAmount(takeAmount);
            deduction.setUnit(row.getUnit());
            deduction.setExpirationDate(row.getExpirationDate());
            pantryDeductionRepository.save(deduction);

            if (usesWholeRow) {
                pantryItemRepository.delete(row);
                usableItems.remove(row);
            } else {
                row.setAmount(round2(row.getAmount() - takeAmount));
                pantryItemRepository.save(row);
            }

            left -= takeGrams;
            taken = true;
        }
        return taken;
    }

    /**
     * Builds the preview of one product: the needed and deducted grams, the current stock
     * and the earliest expiration date.
     */
    private PantryConsumptionPreviewResponse.Item buildPreviewItem(
            Ingredient ingredient,
            double requiredGrams,
            double deductGrams,
            List<PantryItem> rows,
            LocalDate today) {
        Map<String, Double> amountsByUnit = new LinkedHashMap<>();
        double stockGrams = 0;
        LocalDate earliestExpiration = null;

        for (PantryItem row : rows) {
            Double grams = UnitConverter.toGrams(row.getAmount(), row.getUnit(), ingredient);
            if (grams == null) {
                continue;
            }
            stockGrams += grams;
            amountsByUnit.merge(row.getUnit(), row.getAmount(), Double::sum);
            if (row.getExpirationDate() != null
                    && (earliestExpiration == null || row.getExpirationDate().isBefore(earliestExpiration))) {
                earliestExpiration = row.getExpirationDate();
            }
        }

        List<PantryConsumptionPreviewResponse.StockAmount> stock = new ArrayList<>();
        amountsByUnit.forEach((unit, amount) -> stock.add(PantryConsumptionPreviewResponse.StockAmount.builder()
                .amount(round2(amount))
                .unit(unit)
                .build()));

        boolean expiringSoon = earliestExpiration != null
                && ChronoUnit.DAYS.between(today, earliestExpiration) <= EXPIRING_SOON_DAYS;

        return PantryConsumptionPreviewResponse.Item.builder()
                .ingredientId(ingredient.getId())
                .name(ingredient.getName())
                .nameEn(ingredient.getNameEn())
                .requiredGrams(round1(requiredGrams))
                .deductGrams(round1(deductGrams))
                .pieceWeightG(ingredient.getPieceWeightG())
                .packageWeightG(ingredient.getPackageWeightG())
                .stock(stock)
                .stockGrams(round1(stockGrams))
                .earliestExpiration(earliestExpiration)
                .expiringSoon(expiringSoon)
                .build();
    }

    /**
     * Ingredients changed for an entry that is not saved yet, in grams for one serving.
     */
    private List<EntryIngredients.Item> draftIngredients(List<ScheduledMealIngredientRequest> requested) {
        List<EntryIngredients.Item> items = new ArrayList<>();
        for (ScheduledMealIngredientRequest req : requested) {
            Ingredient ingredient = ingredientRepository.findById(req.getIngredientId())
                    .orElseThrow(() -> new ResourceNotFoundException("Ingredient not found: " + req.getIngredientId()));
            items.add(new EntryIngredients.Item(ingredient, req.getGramsPerServing()));
        }
        return items;
    }

    /**
     * Describes an entry that is about to be added in the diary and has no id yet.
     */
    private PlannedUse buildDraftUse(PantryConsumptionPreviewRequest request, User currentUser) {
        boolean hasMeal = request.getMealId() != null;
        boolean hasIngredient = request.getIngredientId() != null;
        if (hasMeal == hasIngredient) {
            throw new IllegalArgumentException("Provide scheduledMealIds, or either mealId or ingredientId.");
        }
        if (request.getServings() == null || request.getServings() <= 0) {
            throw new IllegalArgumentException("Servings must be positive.");
        }

        if (hasMeal) {
            Meal meal = mealRepository.findById(request.getMealId())
                    .filter(m -> m.isPublic()
                            || (m.getUser() != null && m.getUser().getId().equals(currentUser.getId())))
                    .orElseThrow(() -> new ResourceNotFoundException("Meal not found: " + request.getMealId()));
            List<EntryIngredients.Item> ingredients = request.getIngredients() == null
                    ? EntryIngredients.forRecipe(meal)
                    : draftIngredients(request.getIngredients());
            return PlannedUse.forMeal(null, meal, ingredients, request.getServings(), null, null, null);
        }

        Ingredient ingredient = ingredientRepository.findById(request.getIngredientId())
                .filter(i -> !i.isHidden())
                .orElseThrow(() -> new ResourceNotFoundException("Ingredient not found: " + request.getIngredientId()));
        return PlannedUse.forIngredient(null, ingredient, request.getServings(), null, null);
    }

    /** Loads a schedule entry only if it belongs to the given user. */
    private ScheduledMeal findOwnedEntry(UUID id, User currentUser) {
        return scheduledMealRepository.findByIdAndUserId(id, currentUser.getId())
                .orElseThrow(() -> new ResourceNotFoundException("Scheduled meal not found: " + id));
    }

    /**
     * Non-expired pantry rows linked to database ingredients, earliest expiration first.
     */
    private List<PantryItem> getUsablePantryItems(User currentUser) {
        Optional<Pantry> pantry = pantryRepository.findByUserId(currentUser.getId());
        if (pantry.isEmpty()) {
            return Collections.emptyList();
        }
        LocalDate today = LocalDate.now();
        return pantryItemRepository.findAllByPantryIdOrderByExpirationDate(pantry.get().getId())
                .stream()
                .filter(pi -> pi.getIngredient() != null)
                .filter(pi -> pi.getExpirationDate() == null || !pi.getExpirationDate().isBefore(today))
                .toList();
    }

    /** Selects the pantry rows that contain the given ingredient, keeping their order. */
    private List<PantryItem> rowsFor(List<PantryItem> items, UUID ingredientId) {
        return items.stream()
                .filter(pi -> pi.getIngredient().getId().equals(ingredientId))
                .toList();
    }

    /** Rounds a value to one decimal place. */
    private static double round1(double value) {
        return Math.round(value * 10.0) / 10.0;
    }

    /** Rounds a value to two decimal places. */
    private static double round2(double value) {
        return Math.round(value * 100.0) / 100.0;
    }

    /**
     * Amount of one ingredient needed by an entry.
     *
     * @param ingredient the needed ingredient
     * @param grams      the needed amount in grams
     */
    private record IngredientNeed(Ingredient ingredient, double grams) {
    }

    /**
     * The ingredients one entry uses, with the details shown in the preview.
     *
     * @param scheduledMealId ID of the schedule entry, or null if it is not saved yet
     * @param name            main name of the meal or ingredient
     * @param nameEn          English name, if available
     * @param mealType        meal of the day, or null for an unsaved entry
     * @param scheduledDate   day of the entry, or null for an unsaved entry
     * @param servings        number of servings, or grams for a single ingredient
     * @param unit            unit of the servings: "portion" or "g"
     * @param batchServings   all servings of the batch, or null if the meal is not from a batch
     * @param needs           needed ingredients by their ID
     */
    private record PlannedUse(
            UUID scheduledMealId,
            String name,
            String nameEn,
            MealTypeEnum mealType,
            LocalDate scheduledDate,
            double servings,
            String unit,
            Double batchServings,
            Map<UUID, IngredientNeed> needs) {

        /**
         * Describes a saved schedule entry.
         * Returns null for later portions of a meal prep batch, because the whole batch is taken
         * out of the pantry with its cooking-day entry.
         */
        static PlannedUse fromEntry(ScheduledMeal entry) {
            if (entry.getMeal() != null) {
                MealPrepBatch batch = entry.getBatch();
                if (batch != null && !entry.isPrepDay()) {
                    return null;
                }
                Double batchServings = batch != null ? batch.getTotalServings() : null;
                return forMeal(entry.getId(), entry.getMeal(), EntryIngredients.forEntry(entry),
                        entry.getServings(), batchServings, entry.getMealType(), entry.getScheduledDate());
            }
            return forIngredient(entry.getId(), entry.getIngredient(), entry.getServings(),
                    entry.getMealType(), entry.getScheduledDate());
        }

        /**
         * Ingredients are given for one serving: the recipe, or the entry's own list
         * when its ingredients were changed.
         */
        static PlannedUse forMeal(UUID id, Meal meal, List<EntryIngredients.Item> ingredients,
                                  double servings, Double batchServings,
                                  MealTypeEnum mealType, LocalDate date) {
            Map<UUID, IngredientNeed> needs = new LinkedHashMap<>();
            double cookedServings = batchServings != null ? batchServings : servings;
            for (EntryIngredients.Item item : ingredients) {
                Ingredient ingredient = item.ingredient();
                double grams = item.gramsPerServing() * cookedServings;
                needs.merge(ingredient.getId(), new IngredientNeed(ingredient, grams),
                        (a, b) -> new IngredientNeed(a.ingredient(), a.grams() + b.grams()));
            }
            return new PlannedUse(id, meal.getName(), meal.getNameEn(), mealType, date,
                    servings, "portion", batchServings, needs);
        }

        /** Describes an entry that is a single ingredient, with its amount given in grams. */
        static PlannedUse forIngredient(UUID id, Ingredient ingredient, double grams,
                                        MealTypeEnum mealType, LocalDate date) {
            Map<UUID, IngredientNeed> needs = new LinkedHashMap<>();
            needs.put(ingredient.getId(), new IngredientNeed(ingredient, grams));
            return new PlannedUse(id, ingredient.getName(), ingredient.getNameEn(), mealType, date,
                    grams, "g", null, needs);
        }
    }
}
