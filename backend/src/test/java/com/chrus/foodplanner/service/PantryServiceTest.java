package com.chrus.foodplanner.service;

import com.chrus.foodplanner.dto.PantryItemRequest;
import com.chrus.foodplanner.dto.PantryItemResponse;
import com.chrus.foodplanner.dto.PantryItemUpdateRequest;
import com.chrus.foodplanner.dto.PantryResponse;
import com.chrus.foodplanner.exception.ResourceNotFoundException;
import com.chrus.foodplanner.model.Ingredient;
import com.chrus.foodplanner.model.Pantry;
import com.chrus.foodplanner.model.PantryItem;
import com.chrus.foodplanner.model.User;
import com.chrus.foodplanner.repository.IngredientRepository;
import com.chrus.foodplanner.repository.PantryItemRepository;
import com.chrus.foodplanner.repository.PantryRepository;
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
import static org.mockito.Mockito.*;

/**
 * Unit tests for {@link PantryService}, verifying freshness status classification,
 * automatic item merging, updates, deletion, and expired item cleanup.
 */
@ExtendWith(MockitoExtension.class)
class PantryServiceTest {

    @Mock
    private PantryRepository pantryRepository;

    @Mock
    private PantryItemRepository pantryItemRepository;

    @Mock
    private IngredientRepository ingredientRepository;

    @InjectMocks
    private PantryService pantryService;

    /**
     * Verifies that retrieving the pantry classifies items into EXPIRED, EXPIRING_SOON,
     * FRESH, and NO_EXPIRATION and computes accurate summary counters.
     */
    @Test
    void shouldClassifyExpirationStatusesAndCounts_whenGettingPantry() {
        User user = createUser();
        Pantry pantry = createPantry(user);

        PantryItem expired = createCustomItem(pantry, "Yogurt", 200.0, "g", LocalDate.now().minusDays(1));
        PantryItem soon = createCustomItem(pantry, "Milk", 500.0, "ml", LocalDate.now().plusDays(2));
        PantryItem fresh = createCustomItem(pantry, "Rice", 1000.0, "g", LocalDate.now().plusDays(30));
        PantryItem noDate = createCustomItem(pantry, "Salt", 250.0, "g", null);

        when(pantryRepository.findByUserId(user.getId())).thenReturn(Optional.of(pantry));
        when(pantryItemRepository.findAllByPantryIdOrderByExpirationDate(pantry.getId()))
                .thenReturn(List.of(expired, soon, fresh, noDate));

        PantryResponse response = pantryService.getPantry(user);

        assertThat(response.getTotalItems()).isEqualTo(4);
        assertThat(response.getExpiredCount()).isEqualTo(1);
        assertThat(response.getExpiringSoonCount()).isEqualTo(1);
        assertThat(response.getItems())
                .extracting(PantryItemResponse::getExpirationStatus)
                .containsExactly("EXPIRED", "EXPIRING_SOON", "FRESH", "NO_EXPIRATION");
    }

    /**
     * Verifies that adding an item without both ingredientId and customName throws {@link IllegalArgumentException}.
     */
    @Test
    void shouldThrowIllegalArgumentException_whenNeitherIngredientNorCustomNameProvided() {
        User user = createUser();
        PantryItemRequest request = new PantryItemRequest();
        request.setAmount(100.0);

        assertThatThrownBy(() -> pantryService.addItem(request, user))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessage("Provide either ingredientId or customName.");

        verifyNoInteractions(pantryItemRepository);
    }

    /**
     * Verifies that adding an item with a non-existent ingredientId throws {@link ResourceNotFoundException}.
     */
    @Test
    void shouldThrowResourceNotFoundException_whenAddingMissingIngredient() {
        User user = createUser();
        Pantry pantry = createPantry(user);
        UUID missingId = UUID.randomUUID();

        PantryItemRequest request = new PantryItemRequest();
        request.setIngredientId(missingId);
        request.setAmount(200.0);

        when(pantryRepository.findByUserId(user.getId())).thenReturn(Optional.of(pantry));
        when(ingredientRepository.findById(missingId)).thenReturn(Optional.empty());

        assertThatThrownBy(() -> pantryService.addItem(request, user))
                .isInstanceOf(ResourceNotFoundException.class)
                .hasMessage("Ingredient not found: " + missingId);
    }

    /**
     * Verifies that adding an identical ingredient with the same unit and expiration date
     * merges quantities into the existing pantry entry instead of creating a duplicate.
     */
    @Test
    void shouldMergeQuantities_whenMatchingPantryItemAlreadyExists() {
        User user = createUser();
        Pantry pantry = createPantry(user);
        LocalDate expDate = LocalDate.now().plusDays(5);

        Ingredient oats = new Ingredient();
        oats.setId(UUID.randomUUID());
        oats.setName("Oats");

        PantryItem existing = new PantryItem();
        existing.setId(UUID.randomUUID());
        existing.setPantry(pantry);
        existing.setIngredient(oats);
        existing.setAmount(300.0);
        existing.setUnit("g");
        existing.setExpirationDate(expDate);

        PantryItemRequest request = new PantryItemRequest();
        request.setIngredientId(oats.getId());
        request.setAmount(250.0);
        request.setUnit("g");
        request.setExpirationDate(expDate);

        when(pantryRepository.findByUserId(user.getId())).thenReturn(Optional.of(pantry));
        when(ingredientRepository.findById(oats.getId())).thenReturn(Optional.of(oats));
        when(pantryItemRepository.findAllByPantryIdOrderByExpirationDate(pantry.getId()))
                .thenReturn(List.of(existing));
        when(pantryItemRepository.save(existing)).thenReturn(existing);

        PantryItemResponse response = pantryService.addItem(request, user);

        assertThat(response.getAmount()).isEqualTo(550.0);
        assertThat(response.getName()).isEqualTo("Oats");
        verify(pantryItemRepository).save(existing);
        verify(pantryRepository).save(pantry);
    }

    /**
     * Verifies that updating a pantry item modifies its amount and clears the expiration date when requested.
     */
    @Test
    void shouldUpdateItemAndClearExpirationDate() {
        User user = createUser();
        Pantry pantry = createPantry(user);
        PantryItem item = createCustomItem(pantry, "Honey", 300.0, "g", LocalDate.now().plusDays(10));

        PantryItemUpdateRequest request = new PantryItemUpdateRequest();
        request.setAmount(150.0);
        request.setClearExpirationDate(true);

        when(pantryItemRepository.findByIdAndPantryUserId(item.getId(), user.getId()))
                .thenReturn(Optional.of(item));
        when(pantryItemRepository.save(item)).thenReturn(item);

        PantryItemResponse response = pantryService.updateItem(item.getId(), request, user);

        assertThat(response.getAmount()).isEqualTo(150.0);
        assertThat(response.getExpirationDate()).isNull();
        assertThat(response.getExpirationStatus()).isEqualTo("NO_EXPIRATION");
        verify(pantryRepository).save(pantry);
    }

    /**
     * Verifies that updating a non-existent or unowned pantry item throws {@link ResourceNotFoundException}.
     */
    @Test
    void shouldThrowResourceNotFoundException_whenUpdatingMissingItem() {
        User user = createUser();
        UUID missingId = UUID.randomUUID();
        PantryItemUpdateRequest request = new PantryItemUpdateRequest();
        request.setAmount(100.0);

        when(pantryItemRepository.findByIdAndPantryUserId(missingId, user.getId()))
                .thenReturn(Optional.empty());

        assertThatThrownBy(() -> pantryService.updateItem(missingId, request, user))
                .isInstanceOf(ResourceNotFoundException.class)
                .hasMessage("Pantry item not found: " + missingId);
    }

    /**
     * Verifies that deleting a pantry item removes it and updates the pantry timestamp.
     */
    @Test
    void shouldDeleteItemAndUpdatePantryTimestamp() {
        User user = createUser();
        Pantry pantry = createPantry(user);
        PantryItem item = createCustomItem(pantry, "Butter", 200.0, "g", LocalDate.now().plusDays(4));

        when(pantryItemRepository.findByIdAndPantryUserId(item.getId(), user.getId()))
                .thenReturn(Optional.of(item));

        pantryService.deleteItem(item.getId(), user);

        verify(pantryItemRepository).delete(item);
        verify(pantryRepository).save(pantry);
    }

    /**
     * Verifies that deleting expired items returns zero when the user has no pantry yet.
     */
    @Test
    void shouldReturnZero_whenDeletingExpiredItemsWithoutPantry() {
        User user = createUser();
        when(pantryRepository.findByUserId(user.getId())).thenReturn(Optional.empty());

        int deleted = pantryService.deleteExpiredItems(user);

        assertThat(deleted).isZero();
        verifyNoInteractions(pantryItemRepository);
    }

    /**
     * Verifies that deleting expired items removes them and updates the pantry timestamp when count is positive.
     */
    @Test
    void shouldDeleteExpiredItemsAndReturnCount() {
        User user = createUser();
        Pantry pantry = createPantry(user);

        when(pantryRepository.findByUserId(user.getId())).thenReturn(Optional.of(pantry));
        when(pantryItemRepository.deleteExpiredByPantryId(eq(pantry.getId()), any(LocalDate.class)))
                .thenReturn(3);

        int deleted = pantryService.deleteExpiredItems(user);

        assertThat(deleted).isEqualTo(3);
        verify(pantryRepository).save(pantry);
    }

    private User createUser() {
        User user = new User();
        user.setId(UUID.randomUUID());
        return user;
    }

    private Pantry createPantry(User user) {
        Pantry pantry = new Pantry();
        pantry.setId(UUID.randomUUID());
        pantry.setUser(user);
        return pantry;
    }

    private PantryItem createCustomItem(
            Pantry pantry,
            String name,
            double amount,
            String unit,
            LocalDate expirationDate) {
        PantryItem item = new PantryItem();
        item.setId(UUID.randomUUID());
        item.setPantry(pantry);
        item.setCustomName(name);
        item.setAmount(amount);
        item.setUnit(unit);
        item.setExpirationDate(expirationDate);
        return item;
    }
}