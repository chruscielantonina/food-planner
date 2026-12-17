package com.chrus.foodplanner.service;

import com.chrus.foodplanner.dto.*;
import com.chrus.foodplanner.exception.ResourceNotFoundException;
import com.chrus.foodplanner.model.*;
import com.chrus.foodplanner.repository.*;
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
import static org.mockito.ArgumentMatchers.anyList;
import static org.mockito.Mockito.*;

/**
 * Unit tests for {@link ShoppingListService}, verifying ingredient aggregation,
 * pantry stock subtraction, item merging, pantry deduction, and transfer of bought items.
 */
@ExtendWith(MockitoExtension.class)
class ShoppingListServiceTest {

    @Mock
    private ShoppingListRepository shoppingListRepository;

    @Mock
    private ShoppingListItemRepository shoppingListItemRepository;

    @Mock
    private ScheduledMealRepository scheduledMealRepository;

    @Mock
    private IngredientRepository ingredientRepository;

    @Mock
    private PantryRepository pantryRepository;

    @Mock
    private PantryItemRepository pantryItemRepository;

    @Mock
    private PantryService pantryService;

    @InjectMocks
    private ShoppingListService shoppingListService;

    /**
     * Verifies that generating a shopping list throws {@link IllegalArgumentException}
     * when dateFrom is after dateTo.
     */
    @Test
    void shouldThrowIllegalArgumentException_whenDateFromIsAfterDateTo() {
        User user = createUser();
        ShoppingListGenerateRequest request = new ShoppingListGenerateRequest();
        request.setDateFrom(LocalDate.of(2026, 12, 10));
        request.setDateTo(LocalDate.of(2026, 12, 5));

        assertThatThrownBy(() -> shoppingListService.generateShoppingList(request, user))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessage("dateFrom cannot be after dateTo.");

        verifyNoInteractions(shoppingListRepository);
    }

    /**
     * Verifies that generating a shopping list aggregates scheduled meal ingredients,
     * subtracts non-expired pantry stock, and omits ingredients fully covered by the pantry.
     */
    @Test
    void shouldGenerateShoppingListAndSubtractActivePantryStock() {
        User user = createUser();
        LocalDate from = LocalDate.of(2026, 12, 2);
        LocalDate to = LocalDate.of(2026, 12, 4);

        Ingredient rice = createIngredient("Rice");
        Ingredient chicken = createIngredient("Chicken");

        Meal meal = new Meal();
        meal.setId(UUID.randomUUID());
        meal.setName("Chicken & Rice");
        meal.setDefaultServings(1);

        MealIngredient miRice = new MealIngredient();
        miRice.setMeal(meal);
        miRice.setIngredient(rice);
        miRice.setWeightG(100.0);

        MealIngredient miChicken = new MealIngredient();
        miChicken.setMeal(meal);
        miChicken.setIngredient(chicken);
        miChicken.setWeightG(200.0);
        meal.setIngredients(List.of(miRice, miChicken));

        ScheduledMeal scheduled = new ScheduledMeal();
        scheduled.setUser(user);
        scheduled.setMeal(meal);
        scheduled.setServings(2.0);

        Pantry pantry = new Pantry();
        pantry.setId(UUID.randomUUID());
        pantry.setUser(user);

        PantryItem pantryRice = new PantryItem();
        pantryRice.setPantry(pantry);
        pantryRice.setIngredient(rice);
        pantryRice.setAmount(250.0);
        pantryRice.setUnit("g");
        pantryRice.setExpirationDate(LocalDate.now().plusDays(10));

        PantryItem pantryChicken = new PantryItem();
        pantryChicken.setPantry(pantry);
        pantryChicken.setIngredient(chicken);
        pantryChicken.setAmount(150.0);
        pantryChicken.setUnit("g");
        pantryChicken.setExpirationDate(LocalDate.now().plusDays(3));

        ShoppingListGenerateRequest request = new ShoppingListGenerateRequest();
        request.setDateFrom(from);
        request.setDateTo(to);
        request.setSubtractPantry(true);

        when(scheduledMealRepository.findByUserIdAndScheduledDateBetweenOrderByScheduledDateAscCreatedAtAsc(
                user.getId(), from, to)).thenReturn(List.of(scheduled));
        when(pantryRepository.findByUserId(user.getId())).thenReturn(Optional.of(pantry));
        when(pantryItemRepository.findAllByPantryIdOrderByExpirationDate(pantry.getId()))
                .thenReturn(List.of(pantryRice, pantryChicken));
        when(shoppingListRepository.saveAndFlush(any(ShoppingList.class))).thenAnswer(invocation -> {
            ShoppingList list = invocation.getArgument(0);
            list.setId(UUID.randomUUID());
            return list;
        });
        when(shoppingListItemRepository.saveAll(anyList())).thenAnswer(invocation -> invocation.getArgument(0));

        ShoppingListResponse response = shoppingListService.generateShoppingList(request, user);

        assertThat(response.getName()).isEqualTo("02.12.2026 - 04.12.2026");
        assertThat(response.getItems()).hasSize(1);
        assertThat(response.getItems().get(0).getName()).isEqualTo("Chicken");
        assertThat(response.getItems().get(0).getAmount()).isEqualTo(250.0);
    }

    /**
     * Verifies that food added directly in the diary is left out of a generated shopping list.
     */
    @Test
    void shouldSkipDiaryOnlyEntries_whenGeneratingShoppingList() {
        User user = createUser();
        LocalDate from = LocalDate.of(2026, 12, 2);
        LocalDate to = LocalDate.of(2026, 12, 2);

        Ingredient rice = createIngredient("Rice");
        Ingredient apple = createIngredient("Apple");

        ScheduledMeal planned = new ScheduledMeal();
        planned.setUser(user);
        planned.setIngredient(rice);
        planned.setServings(100.0);

        ScheduledMeal diaryOnly = new ScheduledMeal();
        diaryOnly.setUser(user);
        diaryOnly.setIngredient(apple);
        diaryOnly.setServings(150.0);
        diaryOnly.setEaten(true);
        diaryOnly.setAddedInDiary(true);

        ShoppingListGenerateRequest request = new ShoppingListGenerateRequest();
        request.setDateFrom(from);
        request.setDateTo(to);
        request.setSubtractPantry(false);

        when(scheduledMealRepository.findByUserIdAndScheduledDateBetweenOrderByScheduledDateAscCreatedAtAsc(
                user.getId(), from, to)).thenReturn(List.of(planned, diaryOnly));
        when(shoppingListRepository.saveAndFlush(any(ShoppingList.class))).thenAnswer(invocation -> {
            ShoppingList list = invocation.getArgument(0);
            list.setId(UUID.randomUUID());
            return list;
        });
        when(shoppingListItemRepository.saveAll(anyList())).thenAnswer(invocation -> invocation.getArgument(0));

        ShoppingListResponse response = shoppingListService.generateShoppingList(request, user);

        assertThat(response.getItems()).hasSize(1);
        assertThat(response.getItems().get(0).getName()).isEqualTo("Rice");
    }

    /**
     * Verifies that adding an unbought custom item that already exists on the list
     * merges the quantities instead of creating a duplicate entry.
     */
    /**
     * Verifies that a planned meal whose ingredients were changed for that day
     * is bought by the changed amounts instead of the recipe.
     */
    @Test
    void shouldUseChangedIngredients_whenEntryIngredientsWereEdited() {
        User user = createUser();
        LocalDate day = LocalDate.of(2026, 12, 2);

        Ingredient rice = createIngredient("Rice");
        Ingredient cheese = createIngredient("Cheese");
        Ingredient tomato = createIngredient("Tomato");

        Meal meal = new Meal();
        meal.setId(UUID.randomUUID());
        meal.setName("Rice with cheese");
        meal.setDefaultServings(1);
        MealIngredient miRice = new MealIngredient();
        miRice.setMeal(meal);
        miRice.setIngredient(rice);
        miRice.setWeightG(100.0);
        MealIngredient miCheese = new MealIngredient();
        miCheese.setMeal(meal);
        miCheese.setIngredient(cheese);
        miCheese.setWeightG(40.0);
        meal.setIngredients(List.of(miRice, miCheese));

        ScheduledMeal planned = new ScheduledMeal();
        planned.setUser(user);
        planned.setMeal(meal);
        planned.setServings(2.0);
        // This day: less rice, no cheese, a tomato added
        planned.getCustomIngredients().add(customIngredient(planned, rice, 80.0, 0));
        planned.getCustomIngredients().add(customIngredient(planned, tomato, 50.0, 1));

        ShoppingListGenerateRequest request = new ShoppingListGenerateRequest();
        request.setDateFrom(day);
        request.setDateTo(day);
        request.setSubtractPantry(false);

        when(scheduledMealRepository.findByUserIdAndScheduledDateBetweenOrderByScheduledDateAscCreatedAtAsc(
                user.getId(), day, day)).thenReturn(List.of(planned));
        when(shoppingListRepository.saveAndFlush(any(ShoppingList.class))).thenAnswer(invocation -> {
            ShoppingList list = invocation.getArgument(0);
            list.setId(UUID.randomUUID());
            return list;
        });
        when(shoppingListItemRepository.saveAll(anyList())).thenAnswer(invocation -> invocation.getArgument(0));

        ShoppingListResponse response = shoppingListService.generateShoppingList(request, user);

        assertThat(response.getItems()).extracting(ShoppingListItemResponse::getName)
                .containsExactlyInAnyOrder("Rice", "Tomato");
        assertThat(response.getItems()).filteredOn(i -> i.getName().equals("Rice"))
                .singleElement().satisfies(i -> assertThat(i.getAmount()).isEqualTo(160.0));
        assertThat(response.getItems()).filteredOn(i -> i.getName().equals("Tomato"))
                .singleElement().satisfies(i -> assertThat(i.getAmount()).isEqualTo(100.0));
    }

    private ScheduledMealIngredient customIngredient(ScheduledMeal entry, Ingredient ingredient,
                                                     double gramsPerServing, int position) {
        ScheduledMealIngredient smi = new ScheduledMealIngredient();
        smi.setScheduledMeal(entry);
        smi.setIngredient(ingredient);
        smi.setGramsPerServing(gramsPerServing);
        smi.setPosition(position);
        return smi;
    }

    @Test
    void shouldMergeQuantities_whenAddingMatchingUnboughtItem() {
        User user = createUser();
        ShoppingList list = createShoppingList(user);

        ShoppingListItem existing = new ShoppingListItem();
        existing.setId(UUID.randomUUID());
        existing.setShoppingList(list);
        existing.setCustomName("Paper Towels");
        existing.setAmount(2.0);
        existing.setUnit("szt");
        existing.setBought(false);

        ShoppingListItemRequest request = new ShoppingListItemRequest();
        request.setCustomName("Paper Towels");
        request.setAmount(3.0);
        request.setUnit("szt");

        when(shoppingListRepository.findByIdAndUserId(list.getId(), user.getId())).thenReturn(Optional.of(list));
        when(shoppingListItemRepository.findByShoppingListIdOrderByIsBoughtAscIdAsc(list.getId()))
                .thenReturn(List.of(existing));
        when(shoppingListItemRepository.save(existing)).thenReturn(existing);
        when(pantryRepository.findByUserId(user.getId())).thenReturn(Optional.empty());

        ShoppingListItemResponse response = shoppingListService.addItem(list.getId(), request, user);

        assertThat(response.getAmount()).isEqualTo(5.0);
        verify(shoppingListItemRepository).save(existing);
    }

    /**
     * Verifies that updating a non-existent shopping list item throws {@link ResourceNotFoundException}.
     */
    @Test
    void shouldThrowResourceNotFoundException_whenUpdatingMissingItem() {
        User user = createUser();
        UUID listId = UUID.randomUUID();
        UUID itemId = UUID.randomUUID();
        ShoppingListItemUpdateRequest request = new ShoppingListItemUpdateRequest();
        request.setIsBought(true);

        when(shoppingListItemRepository.findByIdAndShoppingListIdAndShoppingListUserId(itemId, listId, user.getId()))
                .thenReturn(Optional.empty());

        assertThatThrownBy(() -> shoppingListService.updateItem(listId, itemId, request, user))
                .isInstanceOf(ResourceNotFoundException.class)
                .hasMessage("Shopping list item not found: " + itemId);
    }

    /**
     * Verifies that deducting pantry items deletes fully covered unbought items
     * and reduces quantities of partially covered items.
     */
    @Test
    void shouldDeductPantryItems_deletingFullyCoveredAndReducingPartiallyCovered() {
        User user = createUser();
        ShoppingList list = createShoppingList(user);
        Ingredient oats = createIngredient("Oats");
        Ingredient milk = createIngredient("Milk");

        ShoppingListItem oatsItem = new ShoppingListItem();
        oatsItem.setId(UUID.randomUUID());
        oatsItem.setShoppingList(list);
        oatsItem.setIngredient(oats);
        oatsItem.setAmount(100.0);
        oatsItem.setUnit("g");
        oatsItem.setBought(false);

        ShoppingListItem milkItem = new ShoppingListItem();
        milkItem.setId(UUID.randomUUID());
        milkItem.setShoppingList(list);
        milkItem.setIngredient(milk);
        milkItem.setAmount(500.0);
        milkItem.setUnit("ml");
        milkItem.setBought(false);

        Pantry pantry = new Pantry();
        pantry.setId(UUID.randomUUID());
        pantry.setUser(user);

        PantryItem pantryOats = new PantryItem();
        pantryOats.setIngredient(oats);
        pantryOats.setAmount(150.0);
        pantryOats.setUnit("g");

        PantryItem pantryMilk = new PantryItem();
        pantryMilk.setIngredient(milk);
        pantryMilk.setAmount(200.0);
        pantryMilk.setUnit("ml");

        when(shoppingListRepository.findByIdAndUserId(list.getId(), user.getId())).thenReturn(Optional.of(list));
        when(shoppingListItemRepository.findByShoppingListIdOrderByIsBoughtAscIdAsc(list.getId()))
                .thenReturn(List.of(oatsItem, milkItem))
                .thenReturn(List.of(milkItem));
        when(pantryRepository.findByUserId(user.getId())).thenReturn(Optional.of(pantry));
        when(pantryItemRepository.findAllByPantryIdOrderByExpirationDate(pantry.getId()))
                .thenReturn(List.of(pantryOats, pantryMilk));

        ShoppingListResponse response = shoppingListService.deductPantryItems(list.getId(), user);

        verify(shoppingListItemRepository).delete(oatsItem);
        assertThat(milkItem.getAmount()).isEqualTo(300.0);
        verify(shoppingListItemRepository).save(milkItem);
        assertThat(response.getItems()).hasSize(1);
    }

    /**
     * Verifies that pantry stock already subtracted from an item (e.g. during generation)
     * is not subtracted a second time, and only new stock reduces the amount.
     */
    @Test
    void shouldNotDeductSamePantryStockTwice() {
        User user = createUser();
        ShoppingList list = createShoppingList(user);
        Ingredient eggs = createIngredient("Eggs");

        ShoppingListItem eggsItem = new ShoppingListItem();
        eggsItem.setId(UUID.randomUUID());
        eggsItem.setShoppingList(list);
        eggsItem.setIngredient(eggs);
        eggsItem.setAmount(210.0);
        eggsItem.setUnit("g");
        eggsItem.setBought(false);
        eggsItem.setPantryDeductedAmount(30.0);

        Pantry pantry = new Pantry();
        pantry.setId(UUID.randomUUID());
        pantry.setUser(user);

        PantryItem pantryEggs = new PantryItem();
        pantryEggs.setIngredient(eggs);
        pantryEggs.setAmount(30.0);
        pantryEggs.setUnit("g");

        when(shoppingListRepository.findByIdAndUserId(list.getId(), user.getId())).thenReturn(Optional.of(list));
        when(shoppingListItemRepository.findByShoppingListIdOrderByIsBoughtAscIdAsc(list.getId()))
                .thenReturn(List.of(eggsItem));
        when(pantryRepository.findByUserId(user.getId())).thenReturn(Optional.of(pantry));
        when(pantryItemRepository.findAllByPantryIdOrderByExpirationDate(pantry.getId()))
                .thenReturn(List.of(pantryEggs));

        ShoppingListResponse first = shoppingListService.deductPantryItems(list.getId(), user);
        assertThat(eggsItem.getAmount()).isEqualTo(210.0);
        assertThat(first.getItems().get(0).getPantryDeductedAmount()).isEqualTo(30.0);
        verify(shoppingListItemRepository, never()).save(any(ShoppingListItem.class));

        // 50 g more eggs arrive in the pantry: only the new 50 g is subtracted
        pantryEggs.setAmount(80.0);
        shoppingListService.deductPantryItems(list.getId(), user);
        assertThat(eggsItem.getAmount()).isEqualTo(160.0);
        assertThat(eggsItem.getPantryDeductedAmount()).isEqualTo(80.0);
    }

    /**
     * Verifies that pantry stock kept in pieces is converted to grams through the ingredient's
     * piece weight, while stock in a unit without a known weight is ignored.
     */
    @Test
    void shouldConvertPantryPiecesToGrams_whenDeductingFromGramItem() {
        User user = createUser();
        ShoppingList list = createShoppingList(user);
        Ingredient avocado = createIngredient("Avocado");
        avocado.setPieceWeightG(140.0);

        ShoppingListItem avocadoItem = new ShoppingListItem();
        avocadoItem.setId(UUID.randomUUID());
        avocadoItem.setShoppingList(list);
        avocadoItem.setIngredient(avocado);
        avocadoItem.setAmount(1000.0);
        avocadoItem.setUnit("g");
        avocadoItem.setBought(false);

        Pantry pantry = new Pantry();
        pantry.setId(UUID.randomUUID());
        pantry.setUser(user);

        PantryItem pantryPieces = new PantryItem();
        pantryPieces.setIngredient(avocado);
        pantryPieces.setAmount(6.0);
        pantryPieces.setUnit("szt.");

        // No package weight is set, so this row cannot be converted and must be skipped
        PantryItem pantryPackage = new PantryItem();
        pantryPackage.setIngredient(avocado);
        pantryPackage.setAmount(1.0);
        pantryPackage.setUnit("opak.");

        when(shoppingListRepository.findByIdAndUserId(list.getId(), user.getId())).thenReturn(Optional.of(list));
        when(shoppingListItemRepository.findByShoppingListIdOrderByIsBoughtAscIdAsc(list.getId()))
                .thenReturn(List.of(avocadoItem));
        when(pantryRepository.findByUserId(user.getId())).thenReturn(Optional.of(pantry));
        when(pantryItemRepository.findAllByPantryIdOrderByExpirationDate(pantry.getId()))
                .thenReturn(List.of(pantryPieces, pantryPackage));

        shoppingListService.deductPantryItems(list.getId(), user);

        assertThat(avocadoItem.getAmount()).isEqualTo(160.0);
        assertThat(avocadoItem.getPantryDeductedAmount()).isEqualTo(840.0);
        verify(shoppingListItemRepository).save(avocadoItem);
    }

    /**
     * Verifies that transferring bought items adds each item to the pantry via {@link PantryService}
     * and deletes the transferred items from the shopping list.
     */
    @Test
    void shouldTransferBoughtItemsToPantryAndDeleteThemFromList() {
        User user = createUser();
        ShoppingList list = createShoppingList(user);
        Ingredient eggs = createIngredient("Eggs");

        ShoppingListItem boughtItem = new ShoppingListItem();
        boughtItem.setId(UUID.randomUUID());
        boughtItem.setShoppingList(list);
        boughtItem.setIngredient(eggs);
        boughtItem.setAmount(6.0);
        boughtItem.setUnit("szt");
        boughtItem.setBought(true);

        PantryItemResponse pantryResponse = PantryItemResponse.builder().name("Eggs").amount(6.0).build();

        when(shoppingListRepository.findByIdAndUserId(list.getId(), user.getId())).thenReturn(Optional.of(list));
        when(shoppingListItemRepository.findByShoppingListIdAndIsBoughtTrue(list.getId()))
                .thenReturn(List.of(boughtItem));
        when(pantryService.addItem(any(PantryItemRequest.class), eq(user))).thenReturn(pantryResponse);

        TransferToPantryResponse response = shoppingListService.transferBoughtToPantry(list.getId(), null, user);

        assertThat(response.getTransferredCount()).isEqualTo(1);
        assertThat(response.getTransferredItems()).containsExactly(pantryResponse);
        verify(shoppingListItemRepository).deleteAll(List.of(boughtItem));
    }

    /**
     * Verifies that a manually created list without a name or dates has no date range,
     * receives the default "Lista zakupów <today>" name, and has no items.
     */
    @Test
    void shouldCreateUndatedEmptyShoppingListWithDefaultName() {
        User user = createUser();
        ShoppingListCreateRequest request = new ShoppingListCreateRequest();

        when(shoppingListRepository.save(any(ShoppingList.class))).thenAnswer(inv -> inv.getArgument(0));
        when(pantryRepository.findByUserId(user.getId())).thenReturn(Optional.empty());

        ShoppingListResponse response = shoppingListService.createShoppingList(request, user);

        LocalDate today = LocalDate.now();
        assertThat(response.getDateFrom()).isNull();
        assertThat(response.getDateTo()).isNull();
        assertThat(response.getName()).isEqualTo(
                "Lista zakupów " + today.format(java.time.format.DateTimeFormatter.ofPattern("dd.MM.yyyy")));
        assertThat(response.getItems()).isEmpty();
        verifyNoInteractions(scheduledMealRepository, shoppingListItemRepository);
    }

    /**
     * Verifies that creating a manual list keeps the trimmed custom name and rejects an inverted date range.
     */
    @Test
    void shouldCreateEmptyShoppingListWithCustomName_andRejectInvertedRange() {
        User user = createUser();
        ShoppingListCreateRequest request = new ShoppingListCreateRequest();
        request.setName("  Weekend party  ");
        request.setDateFrom(LocalDate.of(2026, 12, 12));
        request.setDateTo(LocalDate.of(2026, 12, 13));

        when(shoppingListRepository.save(any(ShoppingList.class))).thenAnswer(inv -> inv.getArgument(0));
        when(pantryRepository.findByUserId(user.getId())).thenReturn(Optional.empty());

        assertThat(shoppingListService.createShoppingList(request, user).getName()).isEqualTo("Weekend party");

        ShoppingListCreateRequest inverted = new ShoppingListCreateRequest();
        inverted.setDateFrom(LocalDate.of(2026, 12, 13));
        inverted.setDateTo(LocalDate.of(2026, 12, 12));
        assertThatThrownBy(() -> shoppingListService.createShoppingList(inverted, user))
                .isInstanceOf(IllegalArgumentException.class);
    }

    private User createUser() {
        User user = new User();
        user.setId(UUID.randomUUID());
        return user;
    }

    private Ingredient createIngredient(String name) {
        Ingredient ingredient = new Ingredient();
        ingredient.setId(UUID.randomUUID());
        ingredient.setName(name);
        return ingredient;
    }

    private ShoppingList createShoppingList(User user) {
        ShoppingList list = new ShoppingList();
        list.setId(UUID.randomUUID());
        list.setUser(user);
        list.setName("Weekly Shopping");
        list.setDateFrom(LocalDate.of(2026, 12, 2));
        list.setDateTo(LocalDate.of(2026, 12, 8));
        return list;
    }
}
