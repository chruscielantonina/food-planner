package com.chrus.foodplanner.service;

import com.chrus.foodplanner.dto.*;
import com.chrus.foodplanner.exception.ResourceNotFoundException;
import com.chrus.foodplanner.model.*;
import com.chrus.foodplanner.repository.*;
import com.chrus.foodplanner.util.EntryIngredients;
import com.chrus.foodplanner.util.PantryReservation;
import com.chrus.foodplanner.util.UnitConverter;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.util.*;
import java.util.stream.Collectors;

/**
 * Service responsible for generating, managing, and synchronizing user shopping lists.
 * It aggregates and scales ingredients from the user's meal schedule (respecting multi-serving
 * meal prep batches), takes into account products already stored in the pantry, allows manual additions and edits,
 * and transfers purchased items directly into the home pantry. Pantry products needed for meals planned before
 * the first day of a list are treated as reserved and never reduce that list.
 */
@Service
@RequiredArgsConstructor
public class ShoppingListService {

    /** Unit used for ingredients from the database when none is given. */
    private static final String DEFAULT_INGREDIENT_UNIT = "g";

    /** Unit used for custom products when none is given (pieces). */
    private static final String DEFAULT_CUSTOM_UNIT = "szt";

    /** Date format used in default list names. */
    private static final DateTimeFormatter LIST_NAME_DATE_FORMAT = DateTimeFormatter.ofPattern("dd.MM.yyyy");

    /** Beginning of the default name of a list without a date range. */
    private static final String UNDATED_LIST_NAME_PREFIX = "Lista zakupów ";

    /** Provides access to the shopping lists. */
    private final ShoppingListRepository shoppingListRepository;

    /** Provides access to the products on shopping lists. */
    private final ShoppingListItemRepository shoppingListItemRepository;

    /** Provides the planned meals from which a list is generated. */
    private final ScheduledMealRepository scheduledMealRepository;

    /** Used to find ingredients added to a list manually. */
    private final IngredientRepository ingredientRepository;

    /** Used to find the user's pantry. */
    private final PantryRepository pantryRepository;

    /** Provides the products stored in the pantry. */
    private final PantryItemRepository pantryItemRepository;

    /** Adds bought products to the pantry. */
    private final PantryService pantryService;

    /**
     * Generates and persists a new shopping list for the given date range based on the user's
     * scheduled meals and standalone ingredients. Multi-serving recipes are scaled to planned
     * portions, batch-cooked meals are counted once on their prep day for the whole batch,
     * and non-expired pantry stock can optionally be subtracted automatically.
     * Stock needed for meals planned before the first day of the list is not subtracted.
     * Entries already moved to the diary are left out, because their ingredients were used,
     * and so are entries added directly in the diary, because they were never planned.
     *
     * @param request     the generation parameters including date range, optional name, and pantry subtraction flag
     * @param currentUser the currently authenticated user
     * @return the newly created {@link ShoppingListResponse} with calculated items
     * @throws IllegalArgumentException if {@code dateFrom} is after {@code dateTo}
     */
    @Transactional
    public ShoppingListResponse generateShoppingList(ShoppingListGenerateRequest request, User currentUser) {
        if (request.getDateFrom().isAfter(request.getDateTo())) {
            throw new IllegalArgumentException("dateFrom cannot be after dateTo.");
        }

        List<ScheduledMeal> scheduleEntries = scheduledMealRepository
                .findByUserIdAndScheduledDateBetweenOrderByScheduledDateAscCreatedAtAsc(
                        currentUser.getId(),
                        request.getDateFrom(),
                        request.getDateTo()
                );

        Map<UUID, Ingredient> ingredientsById = new LinkedHashMap<>();
        Map<UUID, Double> requiredGramsByIngredient = new LinkedHashMap<>();
        Set<UUID> processedBatchIds = new HashSet<>();

        for (ScheduledMeal entry : scheduleEntries) {
            if (entry.isEaten() || entry.isAddedInDiary()) {
                continue;
            }
            if (entry.getBatch() != null) {
                MealPrepBatch batch = entry.getBatch();
                if (!entry.isPrepDay() || !processedBatchIds.add(batch.getId())) {
                    continue;
                }
                Meal meal = entry.getMeal();
                if (meal != null) {
                    accumulateMealIngredients(meal, batch.getTotalServings(), ingredientsById, requiredGramsByIngredient);
                }
            } else if (entry.getMeal() != null) {
                for (EntryIngredients.Item item : EntryIngredients.forEntry(entry)) {
                    Ingredient ing = item.ingredient();
                    ingredientsById.putIfAbsent(ing.getId(), ing);
                    requiredGramsByIngredient.merge(ing.getId(), item.gramsPerServing() * entry.getServings(), Double::sum);
                }
            } else if (entry.getIngredient() != null) {
                Ingredient ing = entry.getIngredient();
                ingredientsById.putIfAbsent(ing.getId(), ing);
                requiredGramsByIngredient.merge(ing.getId(), entry.getServings(), Double::sum);
            }
        }

        List<PantryItem> activePantryItems = getFreePantryItems(currentUser, request.getDateFrom());
        boolean shouldSubtractPantry = !Boolean.FALSE.equals(request.getSubtractPantry());

        Map<UUID, Double> deductedGramsByIngredient = new HashMap<>();
        if (shouldSubtractPantry && !activePantryItems.isEmpty()) {
            Map<UUID, Double> pantryGramsByIngredient = buildPantryIngredientTotals(activePantryItems, DEFAULT_INGREDIENT_UNIT);
            for (Map.Entry<UUID, Double> pantryEntry : pantryGramsByIngredient.entrySet()) {
                UUID ingId = pantryEntry.getKey();
                if (requiredGramsByIngredient.containsKey(ingId)) {
                    double required = requiredGramsByIngredient.get(ingId);
                    double remaining = required - pantryEntry.getValue();
                    requiredGramsByIngredient.put(ingId, remaining);
                    deductedGramsByIngredient.put(ingId, Math.min(required, pantryEntry.getValue()));
                }
            }
        }

        ShoppingList shoppingList = new ShoppingList();
        shoppingList.setUser(currentUser);
        shoppingList.setDateFrom(request.getDateFrom());
        shoppingList.setDateTo(request.getDateTo());

        String resolvedName = (request.getName() != null && !request.getName().isBlank())
                ? request.getName().trim()
                : buildDefaultName(request.getDateFrom(), request.getDateTo());
        shoppingList.setName(resolvedName);

        ShoppingList savedList = shoppingListRepository.saveAndFlush(shoppingList);

        List<ShoppingListItem> itemsToSave = new ArrayList<>();
        for (Map.Entry<UUID, Double> entry : requiredGramsByIngredient.entrySet()) {
            double neededAmount = round1(entry.getValue());
            if (neededAmount <= 0) {
                continue;
            }
            ShoppingListItem item = new ShoppingListItem();
            item.setShoppingList(savedList);
            item.setIngredient(ingredientsById.get(entry.getKey()));
            item.setAmount(neededAmount);
            item.setUnit(DEFAULT_INGREDIENT_UNIT);
            item.setBought(false);
            item.setPantryDeductedAmount(round2(deductedGramsByIngredient.getOrDefault(entry.getKey(), 0.0)));
            itemsToSave.add(item);
        }

        List<ShoppingListItem> savedItems = shoppingListItemRepository.saveAll(itemsToSave);
        return buildListResponse(savedList, savedItems, activePantryItems);
    }

    /**
     * Creates an empty shopping list without generating items from the meal plan, so the user
     * can build it manually. The date range is optional: when both dates are missing the list
     * has no date range, and when only one is given it is used for both ends. A blank name falls
     * back to the default date-range name, or to "Lista zakupów dd.MM.yyyy" (today) for an undated list.
     *
     * @param request     the creation parameters with an optional name and optional date range
     * @param currentUser the currently authenticated user
     * @return the newly created, empty {@link ShoppingListResponse}
     * @throws IllegalArgumentException if {@code dateFrom} is after {@code dateTo}
     */
    @Transactional
    public ShoppingListResponse createShoppingList(ShoppingListCreateRequest request, User currentUser) {
        LocalDate dateFrom = request.getDateFrom() != null ? request.getDateFrom() : request.getDateTo();
        LocalDate dateTo = request.getDateTo() != null ? request.getDateTo() : dateFrom;
        if (dateFrom != null && dateFrom.isAfter(dateTo)) {
            throw new IllegalArgumentException("dateFrom cannot be after dateTo.");
        }

        ShoppingList shoppingList = new ShoppingList();
        shoppingList.setUser(currentUser);
        shoppingList.setDateFrom(dateFrom);
        shoppingList.setDateTo(dateTo);
        shoppingList.setName((request.getName() != null && !request.getName().isBlank())
                ? request.getName().trim()
                : buildDefaultName(dateFrom, dateTo));

        ShoppingList savedList = shoppingListRepository.save(shoppingList);
        return buildListResponse(savedList, Collections.emptyList(), getFreePantryItems(currentUser, dateFrom));
    }

    /**
     * Updates the display name of an existing shopping list after verifying ownership.
     *
     * @param listId      the unique identifier of the shopping list to rename
     * @param request     the DTO containing the new non-blank list name
     * @param currentUser the currently authenticated user
     * @return the updated {@link ShoppingListResponse}
     * @throws ResourceNotFoundException if the shopping list does not exist or does not belong to the user
     */
    @Transactional
    public ShoppingListResponse updateShoppingList(
            UUID listId,
            ShoppingListUpdateRequest request,
            User currentUser) {
        ShoppingList list = findOwnedList(listId, currentUser);
        list.setName(request.getName().trim());
        ShoppingList updated = shoppingListRepository.save(list);

        List<ShoppingListItem> items = shoppingListItemRepository
                .findByShoppingListIdOrderByIsBoughtAscIdAsc(updated.getId());
        List<PantryItem> activePantryItems = getFreePantryItems(currentUser, updated.getDateFrom());
        return buildListResponse(updated, items, activePantryItems);
    }

    /**
     * Retrieves all shopping lists belonging to the authenticated user, ordered from newest to oldest.
     *
     * @param currentUser the currently authenticated user
     * @return a list of {@link ShoppingListResponse} DTOs
     */
    @Transactional(readOnly = true)
    public List<ShoppingListResponse> getUserShoppingLists(User currentUser) {
        List<PantryItem> activePantryItems = getActivePantryItems(currentUser);
        return shoppingListRepository.findByUserIdOrderByCreatedAtDesc(currentUser.getId())
                .stream()
                .map(list -> {
                    List<ShoppingListItem> items = shoppingListItemRepository
                            .findByShoppingListIdOrderByIsBoughtAscIdAsc(list.getId());
                    return buildListResponse(list, items,
                            withoutReservedStock(activePantryItems, list.getDateFrom(), currentUser));
                })
                .collect(Collectors.toList());
    }

    /**
     * Retrieves a single shopping list by ID after verifying ownership.
     *
     * @param listId      the unique identifier of the shopping list
     * @param currentUser the currently authenticated user
     * @return the populated {@link ShoppingListResponse}
     * @throws ResourceNotFoundException if the shopping list does not exist or does not belong to the user
     */
    @Transactional(readOnly = true)
    public ShoppingListResponse getShoppingList(UUID listId, User currentUser) {
        ShoppingList list = findOwnedList(listId, currentUser);
        List<ShoppingListItem> items = shoppingListItemRepository
                .findByShoppingListIdOrderByIsBoughtAscIdAsc(list.getId());
        List<PantryItem> activePantryItems = getFreePantryItems(currentUser, list.getDateFrom());
        return buildListResponse(list, items, activePantryItems);
    }

    /**
     * Permanently deletes an entire shopping list and all of its items.
     *
     * @param listId      the unique identifier of the shopping list to remove
     * @param currentUser the currently authenticated user
     * @throws ResourceNotFoundException if the shopping list does not exist or does not belong to the user
     */
    @Transactional
    public void deleteShoppingList(UUID listId, User currentUser) {
        ShoppingList list = findOwnedList(listId, currentUser);
        shoppingListRepository.delete(list);
    }

    /**
     * Adds an extra item (either a database ingredient or a custom non-diet item) to an existing
     * shopping list. If an unbought entry with the same product and unit already exists on the list,
     * their quantities are summed.
     *
     * @param listId      the unique identifier of the target shopping list
     * @param request     the DTO describing the item to add
     * @param currentUser the currently authenticated user
     * @return the created or updated {@link ShoppingListItemResponse}
     * @throws IllegalArgumentException  if neither {@code ingredientId} nor {@code customName} is provided
     * @throws ResourceNotFoundException if the shopping list or referenced ingredient does not exist
     */
    @Transactional
    public ShoppingListItemResponse addItem(UUID listId, ShoppingListItemRequest request, User currentUser) {
        ShoppingList list = findOwnedList(listId, currentUser);

        boolean hasIngredient = request.getIngredientId() != null;
        boolean hasCustomName = request.getCustomName() != null && !request.getCustomName().isBlank();

        if (!hasIngredient && !hasCustomName) {
            throw new IllegalArgumentException("Provide either ingredientId or customName.");
        }

        Ingredient ingredient = null;
        String cleanCustomName = null;
        String resolvedUnit;

        if (hasIngredient) {
            ingredient = ingredientRepository.findById(request.getIngredientId())
                    .orElseThrow(() -> new ResourceNotFoundException("Ingredient not found: " + request.getIngredientId()));
            resolvedUnit = (request.getUnit() != null && !request.getUnit().isBlank())
                    ? request.getUnit().trim()
                    : DEFAULT_INGREDIENT_UNIT;
        } else {
            cleanCustomName = request.getCustomName().trim();
            resolvedUnit = (request.getUnit() != null && !request.getUnit().isBlank())
                    ? request.getUnit().trim()
                    : DEFAULT_CUSTOM_UNIT;
        }

        List<ShoppingListItem> existingItems = shoppingListItemRepository
                .findByShoppingListIdOrderByIsBoughtAscIdAsc(list.getId());

        Optional<ShoppingListItem> matchingItem = findMatchingUnboughtItem(
                existingItems,
                ingredient != null ? ingredient.getId() : null,
                cleanCustomName,
                resolvedUnit
        );

        ShoppingListItem savedItem;
        if (matchingItem.isPresent()) {
            ShoppingListItem existing = matchingItem.get();
            existing.setAmount(round2(existing.getAmount() + request.getAmount()));
            savedItem = shoppingListItemRepository.save(existing);
        } else {
            ShoppingListItem newItem = new ShoppingListItem();
            newItem.setShoppingList(list);
            newItem.setIngredient(ingredient);
            newItem.setCustomName(cleanCustomName);
            newItem.setAmount(round2(request.getAmount()));
            newItem.setUnit(resolvedUnit);
            newItem.setBought(false);
            savedItem = shoppingListItemRepository.save(newItem);
        }

        List<PantryItem> activePantryItems = getFreePantryItems(currentUser, list.getDateFrom());
        return mapToItemResponse(savedItem, activePantryItems);
    }

    /**
     * Partially updates a shopping list item (manual quantity edit, unit change, custom name edit,
     * or toggling its bought status).
     *
     * @param listId      the unique identifier of the parent shopping list
     * @param itemId      the unique identifier of the item to update
     * @param request     the DTO containing the fields to update
     * @param currentUser the currently authenticated user
     * @return the updated {@link ShoppingListItemResponse}
     * @throws ResourceNotFoundException if the item does not exist or does not belong to the user's list
     */
    @Transactional
    public ShoppingListItemResponse updateItem(
            UUID listId,
            UUID itemId,
            ShoppingListItemUpdateRequest request,
            User currentUser) {
        ShoppingListItem item = shoppingListItemRepository
                .findByIdAndShoppingListIdAndShoppingListUserId(itemId, listId, currentUser.getId())
                .orElseThrow(() -> new ResourceNotFoundException("Shopping list item not found: " + itemId));

        if (request.getAmount() != null) {
            item.setAmount(round2(request.getAmount()));
        }
        if (request.getUnit() != null && !request.getUnit().isBlank()) {
            item.setUnit(request.getUnit().trim());
        }
        if (request.getCustomName() != null && !request.getCustomName().isBlank() && item.getIngredient() == null) {
            item.setCustomName(request.getCustomName().trim());
        }
        if (request.getIsBought() != null) {
            item.setBought(request.getIsBought());
        }

        ShoppingListItem updated = shoppingListItemRepository.save(item);
        List<PantryItem> activePantryItems = getFreePantryItems(currentUser, updated.getShoppingList().getDateFrom());
        return mapToItemResponse(updated, activePantryItems);
    }

    /**
     * Removes a single item from the shopping list (for example, when the user already has
     * the product at home and does not need to buy it).
     *
     * @param listId      the unique identifier of the parent shopping list
     * @param itemId      the unique identifier of the item to remove
     * @param currentUser the currently authenticated user
     * @throws ResourceNotFoundException if the item does not exist or does not belong to the user's list
     */
    @Transactional
    public void deleteItem(UUID listId, UUID itemId, User currentUser) {
        ShoppingListItem item = shoppingListItemRepository
                .findByIdAndShoppingListIdAndShoppingListUserId(itemId, listId, currentUser.getId())
                .orElseThrow(() -> new ResourceNotFoundException("Shopping list item not found: " + itemId));

        shoppingListItemRepository.delete(item);
    }

    /**
     * Synchronizes an existing shopping list against current non-expired home pantry stock.
     * Unbought items that are fully covered by pantry stock are deleted, while partially covered
     * items have their required quantities reduced accordingly. Stock that was already subtracted
     * from an item (during generation or a previous deduction) is not subtracted again,
     * and stock needed for meals planned before the first day of the list is left untouched.
     *
     * @param listId      the unique identifier of the shopping list to synchronize
     * @param currentUser the currently authenticated user
     * @return the updated {@link ShoppingListResponse} after subtracting pantry stock
     * @throws ResourceNotFoundException if the shopping list does not exist or does not belong to the user
     */
    @Transactional
    public ShoppingListResponse deductPantryItems(UUID listId, User currentUser) {
        ShoppingList list = findOwnedList(listId, currentUser);
        List<ShoppingListItem> items = shoppingListItemRepository
                .findByShoppingListIdOrderByIsBoughtAscIdAsc(list.getId());
        List<PantryItem> activePantryItems = getFreePantryItems(currentUser, list.getDateFrom());

        for (ShoppingListItem item : items) {
            if (item.isBought()) {
                continue;
            }
            double alreadyDeducted = getPantryDeductedAmount(item);
            double availableInPantry = round2(calculatePantryStockForItem(item, activePantryItems) - alreadyDeducted);
            if (availableInPantry <= 0) {
                continue;
            }

            double remaining = round2(item.getAmount() - availableInPantry);
            if (remaining <= 0) {
                shoppingListItemRepository.delete(item);
            } else {
                item.setAmount(remaining);
                item.setPantryDeductedAmount(round2(alreadyDeducted + availableInPantry));
                shoppingListItemRepository.save(item);
            }
        }

        List<ShoppingListItem> updatedItems = shoppingListItemRepository
                .findByShoppingListIdOrderByIsBoughtAscIdAsc(list.getId());
        return buildListResponse(list, updatedItems, activePantryItems);
    }

    /**
     * Automatically transfers all items marked as bought ({@code isBought = true}) from the
     * specified shopping list into the user's home pantry, then removes those transferred items
     * from the shopping list to prevent accidental duplicate transfers.
     *
     * @param listId      the unique identifier of the shopping list
     * @param request     optional DTO specifying per-item or default expiration dates for transferred items
     * @param currentUser the currently authenticated user
     * @return a {@link TransferToPantryResponse} summarizing how many items were moved and their pantry records
     * @throws ResourceNotFoundException if the shopping list does not exist or does not belong to the user
     */
    @Transactional
    public TransferToPantryResponse transferBoughtToPantry(
            UUID listId,
            TransferToPantryRequest request,
            User currentUser) {
        ShoppingList list = findOwnedList(listId, currentUser);
        List<ShoppingListItem> boughtItems = shoppingListItemRepository
                .findByShoppingListIdAndIsBoughtTrue(list.getId());

        if (boughtItems.isEmpty()) {
            return TransferToPantryResponse.builder()
                    .transferredCount(0)
                    .transferredItems(Collections.emptyList())
                    .build();
        }

        Map<UUID, LocalDate> expirationByItemId = new HashMap<>();
        LocalDate defaultExpiration = null;

        if (request != null) {
            defaultExpiration = request.getDefaultExpirationDate();
            if (request.getItemExpirations() != null) {
                for (TransferToPantryRequest.ItemExpiration entry : request.getItemExpirations()) {
                    if (entry.getItemId() != null) {
                        expirationByItemId.put(entry.getItemId(), entry.getExpirationDate());
                    }
                }
            }
        }

        List<PantryItemResponse> transferred = new ArrayList<>();
        for (ShoppingListItem item : boughtItems) {
            PantryItemRequest pantryReq = new PantryItemRequest();
            if (item.getIngredient() != null) {
                pantryReq.setIngredientId(item.getIngredient().getId());
            } else {
                pantryReq.setCustomName(item.getCustomName());
            }
            pantryReq.setAmount(item.getAmount());
            pantryReq.setUnit(item.getUnit());
            pantryReq.setExpirationDate(expirationByItemId.getOrDefault(item.getId(), defaultExpiration));

            PantryItemResponse addedToPantry = pantryService.addItem(pantryReq, currentUser);
            transferred.add(addedToPantry);
        }

        shoppingListItemRepository.deleteAll(boughtItems);

        return TransferToPantryResponse.builder()
                .transferredCount(transferred.size())
                .transferredItems(transferred)
                .build();
    }

    /**
     * Scales every ingredient of a recipe by (plannedServings / defaultServings)
     * and adds the resulting gram amounts into the running aggregation maps.
     *
     * @param meal                      the meal whose ingredients are added
     * @param plannedServings           the number of servings to buy for
     * @param ingredientsById           the ingredients collected so far, by their ID
     * @param requiredGramsByIngredient the grams collected so far, by ingredient ID
     */
    private void accumulateMealIngredients(
            Meal meal,
            double plannedServings,
            Map<UUID, Ingredient> ingredientsById,
            Map<UUID, Double> requiredGramsByIngredient) {
        if (meal.getIngredients() == null || meal.getIngredients().isEmpty()) {
            return;
        }
        int defaultServings = Math.max(1, meal.getDefaultServings());
        double scaleFactor = plannedServings / defaultServings;

        for (MealIngredient mi : meal.getIngredients()) {
            Ingredient ing = mi.getIngredient();
            if (ing == null) {
                continue;
            }
            double scaledGrams = mi.getWeightG() * scaleFactor;
            ingredientsById.putIfAbsent(ing.getId(), ing);
            requiredGramsByIngredient.merge(ing.getId(), scaledGrams, Double::sum);
        }
    }

    /**
     * Returns how much pantry stock has already been subtracted from the item (null-safe for older rows).
     */
    private double getPantryDeductedAmount(ShoppingListItem item) {
        return item.getPantryDeductedAmount() != null ? item.getPantryDeductedAmount() : 0.0;
    }

    /**
     * Fetches the shopping list only if it belongs to the requesting user.
     */
    private ShoppingList findOwnedList(UUID listId, User currentUser) {
        return shoppingListRepository.findByIdAndUserId(listId, currentUser.getId())
                .orElseThrow(() -> new ResourceNotFoundException("Shopping list not found: " + listId));
    }

    /**
     * Returns only non-expired pantry items (without an expiration date, or expiring today or later),
     * so spoiled products are never treated as usable home stock.
     */
    private List<PantryItem> getActivePantryItems(User currentUser) {
        Optional<Pantry> pantryOpt = pantryRepository.findByUserId(currentUser.getId());
        if (pantryOpt.isEmpty()) {
            return Collections.emptyList();
        }
        LocalDate today = LocalDate.now();
        return pantryItemRepository.findAllByPantryIdOrderByExpirationDate(pantryOpt.get().getId())
                .stream()
                .filter(pi -> pi.getExpirationDate() == null || !pi.getExpirationDate().isBefore(today))
                .collect(Collectors.toList());
    }

    /**
     * Returns the non-expired pantry items that can be used for a list starting on the given day,
     * without the amounts needed for earlier planned meals.
     */
    private List<PantryItem> getFreePantryItems(User currentUser, LocalDate listStart) {
        return withoutReservedStock(getActivePantryItems(currentUser), listStart, currentUser);
    }

    /**
     * Sets aside the stock needed for meals planned from today to the day before the list starts.
     * A list without dates, or one that starts today or earlier, has no earlier meals to reserve for.
     */
    private List<PantryItem> withoutReservedStock(
            List<PantryItem> activePantryItems,
            LocalDate listStart,
            User currentUser) {
        LocalDate today = LocalDate.now();
        if (activePantryItems.isEmpty() || listStart == null || !listStart.isAfter(today)) {
            return activePantryItems;
        }
        List<ScheduledMeal> earlierEntries = scheduledMealRepository
                .findByUserIdAndScheduledDateBetweenOrderByScheduledDateAscCreatedAtAsc(
                        currentUser.getId(),
                        today,
                        listStart.minusDays(1)
                );
        return PantryReservation.freeItems(activePantryItems, earlierEntries);
    }

    /**
     * Sums available non-expired pantry quantities per database ingredient, converted to the given unit.
     * Pantry rows kept in other units (e.g. pieces or packages) are converted through the ingredient's
     * unit weights; rows that cannot be converted are skipped.
     */
    private Map<UUID, Double> buildPantryIngredientTotals(List<PantryItem> activePantryItems, String targetUnit) {
        Map<UUID, Double> totals = new HashMap<>();
        for (PantryItem pi : activePantryItems) {
            if (pi.getIngredient() == null) {
                continue;
            }
            Double converted = UnitConverter.convert(pi.getAmount(), pi.getUnit(), targetUnit, pi.getIngredient());
            if (converted != null) {
                totals.merge(pi.getIngredient().getId(), converted, Double::sum);
            }
        }
        return totals;
    }

    /**
     * Computes how much of a given shopping list item (matching product identity) is currently
     * available and non-expired in the user's pantry, expressed in the item's unit.
     * Pantry rows in another unit are converted (e.g. 6 pieces of avocado to grams).
     */
    private double calculatePantryStockForItem(ShoppingListItem item, List<PantryItem> activePantryItems) {
        double total = 0.0;
        for (PantryItem pi : activePantryItems) {
            boolean sameProduct;
            if (item.getIngredient() != null) {
                sameProduct = pi.getIngredient() != null
                        && pi.getIngredient().getId().equals(item.getIngredient().getId());
            } else {
                sameProduct = pi.getIngredient() == null
                        && pi.getCustomName() != null
                        && item.getCustomName() != null
                        && pi.getCustomName().equalsIgnoreCase(item.getCustomName());
            }
            if (!sameProduct) {
                continue;
            }
            Double converted = UnitConverter.convert(pi.getAmount(), pi.getUnit(), item.getUnit(), item.getIngredient());
            if (converted != null) {
                total += converted;
            }
        }
        return round2(total);
    }

    /**
     * Looks for an existing unbought item on the shopping list with the same product identity
     * and unit so manually added duplicates are merged instead of cluttering the list.
     */
    private Optional<ShoppingListItem> findMatchingUnboughtItem(
            List<ShoppingListItem> items,
            UUID ingredientId,
            String customName,
            String unit) {
        return items.stream()
                .filter(item -> !item.isBought())
                .filter(item -> item.getUnit().equalsIgnoreCase(unit))
                .filter(item -> {
                    if (ingredientId != null) {
                        return item.getIngredient() != null && item.getIngredient().getId().equals(ingredientId);
                    }
                    return item.getIngredient() == null
                            && item.getCustomName() != null
                            && item.getCustomName().equalsIgnoreCase(customName);
                })
                .findFirst();
    }

    /**
     * Assembles the complete ShoppingListResponse DTO with display name, item counters, and pantry stock hints.
     */
    private ShoppingListResponse buildListResponse(
            ShoppingList list,
            List<ShoppingListItem> items,
            List<PantryItem> activePantryItems) {
        List<ShoppingListItemResponse> itemResponses = items.stream()
                .map(item -> mapToItemResponse(item, activePantryItems))
                .collect(Collectors.toList());

        long boughtCount = itemResponses.stream()
                .filter(ShoppingListItemResponse::isBought)
                .count();

        String displayName = (list.getName() != null && !list.getName().isBlank())
                ? list.getName()
                : buildDefaultName(list.getDateFrom(), list.getDateTo());

        return ShoppingListResponse.builder()
                .id(list.getId())
                .name(displayName)
                .dateFrom(list.getDateFrom())
                .dateTo(list.getDateTo())
                .createdAt(list.getCreatedAt())
                .totalItems(itemResponses.size())
                .boughtItems(boughtCount)
                .items(itemResponses)
                .build();
    }

    /**
     * Maps a ShoppingListItem entity to its API response DTO, attaching current pantry stock info.
     */
    private ShoppingListItemResponse mapToItemResponse(ShoppingListItem item, List<PantryItem> activePantryItems) {
        boolean isCustom = item.getIngredient() == null;
        String name = isCustom ? item.getCustomName() : item.getIngredient().getName();
        double inPantry = calculatePantryStockForItem(item, activePantryItems);

        return ShoppingListItemResponse.builder()
                .id(item.getId())
                .ingredientId(isCustom ? null : item.getIngredient().getId())
                .name(name)
                .nameEn(isCustom ? null : item.getIngredient().getNameEn())
                .isCustom(isCustom)
                .amount(item.getAmount())
                .unit(item.getUnit())
                .isBought(item.isBought())
                .inPantryAmount(inPantry)
                .pantryDeductedAmount(Math.min(inPantry, getPantryDeductedAmount(item)))
                .build();
    }

    /**
     * Generates a default human-readable shopping list name from its date range
     * (e.g. "30.11.2026 - 06.12.2026", or a single date if dateFrom equals dateTo).
     * An undated list is named after today's date (e.g. "Lista zakupów 11.12.2026").
     */
    private String buildDefaultName(LocalDate dateFrom, LocalDate dateTo) {
        if (dateFrom == null || dateTo == null) {
            return UNDATED_LIST_NAME_PREFIX + LocalDate.now().format(LIST_NAME_DATE_FORMAT);
        }
        String fromFormatted = dateFrom.format(LIST_NAME_DATE_FORMAT);
        if (dateFrom.equals(dateTo)) {
            return fromFormatted;
        }
        return fromFormatted + " - " + dateTo.format(LIST_NAME_DATE_FORMAT);
    }

    /**
     * Rounds gram quantities to one decimal place for clean display on generated shopping lists.
     */
    private double round1(double value) {
        return Math.round(value * 10.0) / 10.0;
    }

    /**
     * Rounds floating-point quantities to two decimal places to prevent binary precision artifacts.
     */
    private double round2(double value) {
        return Math.round(value * 100.0) / 100.0;
    }
}
