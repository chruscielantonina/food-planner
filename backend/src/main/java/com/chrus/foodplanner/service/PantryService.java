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
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.temporal.ChronoUnit;
import java.util.List;
import java.util.Objects;
import java.util.Optional;
import java.util.UUID;
import java.util.stream.Collectors;

/**
 * Service responsible for managing the user's home pantry inventory.
 * It handles adding, updating, retrieving, and removing pantry items,
 * automatically merges identical items with matching expiration dates,
 * and computes real-time freshness statuses to support Zero Waste meal planning.
 */
@Service
@RequiredArgsConstructor
public class PantryService {

    /** Products with at most this many days left are marked as expiring soon. */
    private static final int EXPIRING_SOON_DAYS = 3;

    /** Provides access to the pantries of users. */
    private final PantryRepository pantryRepository;

    /** Provides access to the products stored in pantries. */
    private final PantryItemRepository pantryItemRepository;

    /** Used to find the ingredient a product is linked to. */
    private final IngredientRepository ingredientRepository;

    /**
     * Retrieves the complete pantry state for the currently authenticated user.
     * Items are sorted chronologically by expiration date (earliest first, items without a date last),
     * and summary counters for expired and soon-to-expire products are calculated on the fly.
     *
     * @param currentUser the currently authenticated user
     * @return a {@link PantryResponse} containing pantry metadata, summary counters, and sorted items
     */
    @Transactional
    public PantryResponse getPantry(User currentUser) {
        Pantry pantry = getOrCreatePantry(currentUser);
        List<PantryItemResponse> items = pantryItemRepository
                .findAllByPantryIdOrderByExpirationDate(pantry.getId())
                .stream()
                .map(this::mapToItemResponse)
                .collect(Collectors.toList());

        long expiredCount = items.stream()
                .filter(i -> "EXPIRED".equals(i.getExpirationStatus()))
                .count();

        long expiringSoonCount = items.stream()
                .filter(i -> "EXPIRING_SOON".equals(i.getExpirationStatus()))
                .count();

        return PantryResponse.builder()
                .id(pantry.getId())
                .updatedAt(pantry.getUpdatedAt())
                .totalItems(items.size())
                .expiredCount(expiredCount)
                .expiringSoonCount(expiringSoonCount)
                .items(items)
                .build();
    }

    /**
     * Fetches all pantry items belonging to the user that are already expired
     * or will expire within the specified number of days.
     *
     * @param days        the lookahead window in days from today (negative values are clamped to 0)
     * @param currentUser the currently authenticated user
     * @return a list of {@link PantryItemResponse} objects expiring on or before the threshold date
     */
    @Transactional(readOnly = true)
    public List<PantryItemResponse> getExpiringItems(int days, User currentUser) {
        LocalDate threshold = LocalDate.now().plusDays(Math.max(0, days));
        return pantryItemRepository.findExpiringItems(currentUser.getId(), threshold)
                .stream()
                .map(this::mapToItemResponse)
                .collect(Collectors.toList());
    }

    /**
     * Adds a new product (either linked to a database {@link Ingredient} or a custom user-defined item)
     * to the user's pantry. If an identical item with the same unit and expiration date already exists,
     * their quantities are summed instead of creating a duplicate entry.
     *
     * @param request     the DTO containing product reference/name, quantity, unit, and optional expiration date
     * @param currentUser the currently authenticated user
     * @return the created or updated {@link PantryItemResponse}
     * @throws IllegalArgumentException  if neither {@code ingredientId} nor {@code customName} is provided
     * @throws ResourceNotFoundException if the referenced ingredient does not exist
     */
    @Transactional
    public PantryItemResponse addItem(PantryItemRequest request, User currentUser) {
        boolean hasIngredient = request.getIngredientId() != null;
        boolean hasCustomName = request.getCustomName() != null && !request.getCustomName().isBlank();

        if (!hasIngredient && !hasCustomName) {
            throw new IllegalArgumentException("Provide either ingredientId or customName.");
        }

        Pantry pantry = getOrCreatePantry(currentUser);
        String resolvedUnit = (request.getUnit() != null && !request.getUnit().isBlank())
                ? request.getUnit().trim()
                : "g";

        Ingredient ingredient = null;
        String cleanCustomName = null;

        if (hasIngredient) {
            ingredient = ingredientRepository.findById(request.getIngredientId())
                    .orElseThrow(() -> new ResourceNotFoundException("Ingredient not found: " + request.getIngredientId()));
        } else {
            cleanCustomName = request.getCustomName().trim();
        }

        List<PantryItem> existingItems = pantryItemRepository.findAllByPantryIdOrderByExpirationDate(pantry.getId());
        Optional<PantryItem> matchingItem = findMatchingItem(
                existingItems,
                ingredient != null ? ingredient.getId() : null,
                cleanCustomName,
                resolvedUnit,
                request.getExpirationDate()
        );

        PantryItem savedItem;
        if (matchingItem.isPresent()) {
            PantryItem existing = matchingItem.get();
            existing.setAmount(round2(existing.getAmount() + request.getAmount()));
            savedItem = pantryItemRepository.save(existing);
        } else {
            PantryItem item = new PantryItem();
            item.setPantry(pantry);
            item.setIngredient(ingredient);
            item.setCustomName(cleanCustomName);
            item.setAmount(round2(request.getAmount()));
            item.setUnit(resolvedUnit);
            item.setExpirationDate(request.getExpirationDate());
            savedItem = pantryItemRepository.save(item);
        }

        pantry.setUpdatedAt(LocalDateTime.now());
        pantryRepository.save(pantry);

        return mapToItemResponse(savedItem);
    }

    /**
     * Partially updates an existing pantry item (quantity, unit, custom name, or expiration date)
     * after verifying that the item belongs to the requesting user.
     *
     * @param itemId      the unique identifier of the pantry item to update
     * @param request     the DTO containing fields to modify
     * @param currentUser the currently authenticated user
     * @return the updated {@link PantryItemResponse}
     * @throws ResourceNotFoundException if the item does not exist or does not belong to the user
     */
    @Transactional
    public PantryItemResponse updateItem(UUID itemId, PantryItemUpdateRequest request, User currentUser) {
        PantryItem item = pantryItemRepository.findByIdAndPantryUserId(itemId, currentUser.getId())
                .orElseThrow(() -> new ResourceNotFoundException("Pantry item not found: " + itemId));

        if (request.getAmount() != null) {
            item.setAmount(round2(request.getAmount()));
        }
        if (request.getUnit() != null && !request.getUnit().isBlank()) {
            item.setUnit(request.getUnit().trim());
        }
        if (request.getCustomName() != null && !request.getCustomName().isBlank() && item.getIngredient() == null) {
            item.setCustomName(request.getCustomName().trim());
        }
        if (Boolean.TRUE.equals(request.getClearExpirationDate())) {
            item.setExpirationDate(null);
        } else if (request.getExpirationDate() != null) {
            item.setExpirationDate(request.getExpirationDate());
        }

        PantryItem updated = pantryItemRepository.save(item);

        Pantry pantry = item.getPantry();
        pantry.setUpdatedAt(LocalDateTime.now());
        pantryRepository.save(pantry);

        return mapToItemResponse(updated);
    }

    /**
     * Removes a specific item from the user's pantry after verifying ownership
     * and updates the parent pantry's last-modified timestamp.
     *
     * @param itemId      the unique identifier of the pantry item to remove
     * @param currentUser the currently authenticated user
     * @throws ResourceNotFoundException if the item does not exist or does not belong to the user
     */
    @Transactional
    public void deleteItem(UUID itemId, User currentUser) {
        PantryItem item = pantryItemRepository.findByIdAndPantryUserId(itemId, currentUser.getId())
                .orElseThrow(() -> new ResourceNotFoundException("Pantry item not found: " + itemId));

        Pantry pantry = item.getPantry();
        pantryItemRepository.delete(item);

        pantry.setUpdatedAt(LocalDateTime.now());
        pantryRepository.save(pantry);
    }

    /**
     * Permanently removes all expired items (with an expiration date strictly before today)
     * from the authenticated user's pantry in a single operation.
     * Updates the pantry's last-modified timestamp if at least one item was removed.
     *
     * @param currentUser the currently authenticated user
     * @return the number of expired items deleted from the pantry
     */
    @Transactional
    public int deleteExpiredItems(User currentUser) {
        Optional<Pantry> pantryOpt = pantryRepository.findByUserId(currentUser.getId());
        if (pantryOpt.isEmpty()) {
            return 0;
        }

        Pantry pantry = pantryOpt.get();
        int deletedCount = pantryItemRepository.deleteExpiredByPantryId(pantry.getId(), LocalDate.now());

        if (deletedCount > 0) {
            pantry.setUpdatedAt(LocalDateTime.now());
            pantryRepository.save(pantry);
        }

        return deletedCount;
    }

    /**
     * Retrieves the pantry assigned to the given user, or lazily creates and persists
     * a new empty pantry if the user has not initialized one yet.
     *
     * @param user the user whose pantry should be retrieved or initialized
     * @return the existing or newly created {@link Pantry} entity
     */
    public Pantry getOrCreatePantry(User user) {
        return pantryRepository.findByUserId(user.getId())
                .orElseGet(() -> {
                    Pantry pantry = new Pantry();
                    pantry.setUser(user);
                    pantry.setUpdatedAt(LocalDateTime.now());
                    return pantryRepository.save(pantry);
                });
    }

    /**
     * Searches existing pantry items for an exact match on product identity
     * (either ingredientId or case-insensitive customName), unit, and expirationDate.
     * Items with different expiration dates are intentionally kept separate so earlier
     * deadlines are never masked.
     */
    private Optional<PantryItem> findMatchingItem(
            List<PantryItem> items,
            UUID ingredientId,
            String customName,
            String unit,
            LocalDate expirationDate) {
        return items.stream()
                .filter(pi -> Objects.equals(pi.getExpirationDate(), expirationDate))
                .filter(pi -> pi.getUnit().equalsIgnoreCase(unit))
                .filter(pi -> {
                    if (ingredientId != null) {
                        return pi.getIngredient() != null && pi.getIngredient().getId().equals(ingredientId);
                    }
                    return pi.getIngredient() == null
                            && pi.getCustomName() != null
                            && pi.getCustomName().equalsIgnoreCase(customName);
                })
                .findFirst();
    }

    /**
     * Maps a {@link PantryItem} entity to its API response representation,
     * dynamically computing the remaining days until expiration and classifying freshness
     * into {@code EXPIRED}, {@code EXPIRING_SOON}, {@code FRESH}, or {@code NO_EXPIRATION}.
     *
     * @param item the pantry item entity to convert
     * @return the populated {@link PantryItemResponse} DTO
     */
    public PantryItemResponse mapToItemResponse(PantryItem item) {
        boolean isCustom = item.getIngredient() == null;
        String name = isCustom ? item.getCustomName() : item.getIngredient().getName();

        Long daysUntilExpiration = null;
        String status = "NO_EXPIRATION";

        if (item.getExpirationDate() != null) {
            daysUntilExpiration = ChronoUnit.DAYS.between(LocalDate.now(), item.getExpirationDate());
            if (daysUntilExpiration < 0) {
                status = "EXPIRED";
            } else if (daysUntilExpiration <= EXPIRING_SOON_DAYS) {
                status = "EXPIRING_SOON";
            } else {
                status = "FRESH";
            }
        }

        return PantryItemResponse.builder()
                .id(item.getId())
                .ingredientId(isCustom ? null : item.getIngredient().getId())
                .name(name)
                .nameEn(isCustom ? null : item.getIngredient().getNameEn())
                .isCustom(isCustom)
                .amount(item.getAmount())
                .unit(item.getUnit())
                .expirationDate(item.getExpirationDate())
                .daysUntilExpiration(daysUntilExpiration)
                .expirationStatus(status)
                .build();
    }

    /**
     * Rounds floating-point quantities to two decimal places to prevent binary
     * floating-point precision artifacts during repeated additions and updates.
     */
    private double round2(double value) {
        return Math.round(value * 100.0) / 100.0;
    }
}