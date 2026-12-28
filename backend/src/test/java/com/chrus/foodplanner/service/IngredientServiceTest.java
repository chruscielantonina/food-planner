package com.chrus.foodplanner.service;

import com.chrus.foodplanner.dto.IngredientRequest;
import com.chrus.foodplanner.dto.IngredientResponse;
import com.chrus.foodplanner.exception.DuplicateResourceException;
import com.chrus.foodplanner.exception.ResourceNotFoundException;
import com.chrus.foodplanner.model.Ingredient;
import com.chrus.foodplanner.model.User;
import com.chrus.foodplanner.model.enums.RoleEnum;
import com.chrus.foodplanner.repository.IngredientRepository;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.security.access.AccessDeniedException;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

/**
 * Unit tests for {@link IngredientService}, verifying ingredient creation,
 * visibility rules, soft deletion, and role-based verification and edit restrictions.
 */
@ExtendWith(MockitoExtension.class)
class IngredientServiceTest {

    @Mock
    private IngredientRepository ingredientRepository;

    @InjectMocks
    private IngredientService ingredientService;

    /**
     * Verifies that an ingredient created by a regular user is saved as unverified and returned with its author's ID.
     */
    @Test
    void shouldCreateUnverifiedIngredient_whenCreatedByRegularUser() {
        User user = createUser(RoleEnum.USER);
        IngredientRequest request = createRequest("Oats", "5901234567890");

        when(ingredientRepository.existsByBarcode("5901234567890")).thenReturn(false);
        when(ingredientRepository.save(any(Ingredient.class))).thenAnswer(invocation -> {
            Ingredient saved = invocation.getArgument(0);
            saved.setId(UUID.randomUUID());
            return saved;
        });

        IngredientResponse response = ingredientService.create(user, request);

        assertThat(response.getName()).isEqualTo("Oats");
        assertThat(response.isVerified()).isFalse();
        assertThat(response.getUserId()).isEqualTo(user.getId());
        verify(ingredientRepository).save(any(Ingredient.class));
    }

    /**
     * Verifies that an ingredient created by an administrator is automatically marked as verified.
     */
    @Test
    void shouldCreateVerifiedIngredient_whenCreatedByAdmin() {
        User admin = createUser(RoleEnum.ADMIN);
        IngredientRequest request = createRequest("Chicken Breast", null);

        when(ingredientRepository.save(any(Ingredient.class))).thenAnswer(invocation -> {
            Ingredient saved = invocation.getArgument(0);
            saved.setId(UUID.randomUUID());
            return saved;
        });

        IngredientResponse response = ingredientService.create(admin, request);

        assertThat(response.isVerified()).isTrue();
    }

    /**
     * Verifies that creating an ingredient with a duplicate barcode throws {@link DuplicateResourceException}.
     */
    @Test
    void shouldThrowDuplicateResourceException_whenBarcodeAlreadyExists() {
        User user = createUser(RoleEnum.USER);
        IngredientRequest request = createRequest("Milk", "5901234567890");

        when(ingredientRepository.existsByBarcode("5901234567890")).thenReturn(true);

        assertThatThrownBy(() -> ingredientService.create(user, request))
                .isInstanceOf(DuplicateResourceException.class)
                .hasMessage("Ingredient with this barcode already exists");

        verify(ingredientRepository, never()).save(any());
    }

    /**
     * Verifies that retrieving a hidden ingredient by a non-owner regular user throws {@link AccessDeniedException}.
     */
    @Test
    void shouldThrowAccessDeniedException_whenGettingHiddenIngredientOfAnotherUser() {
        User owner = createUser(RoleEnum.USER);
        User otherUser = createUser(RoleEnum.USER);
        Ingredient hidden = createIngredient(owner, false, true);

        when(ingredientRepository.findById(hidden.getId())).thenReturn(Optional.of(hidden));

        assertThatThrownBy(() -> ingredientService.getById(otherUser, hidden.getId()))
                .isInstanceOf(AccessDeniedException.class)
                .hasMessage("You do not have access to this hidden ingredient");
    }

    /**
     * Verifies that the owner can retrieve their own hidden ingredient.
     */
    @Test
    void shouldReturnHiddenIngredient_whenRequestedByOwner() {
        User owner = createUser(RoleEnum.USER);
        Ingredient hidden = createIngredient(owner, false, true);

        when(ingredientRepository.findById(hidden.getId())).thenReturn(Optional.of(hidden));

        IngredientResponse response = ingredientService.getById(owner, hidden.getId());

        assertThat(response.getId()).isEqualTo(hidden.getId());
    }

    /**
     * Verifies that a regular user cannot edit a verified ingredient.
     */
    @Test
    void shouldThrowAccessDeniedException_whenRegularUserUpdatesVerifiedIngredient() {
        User user = createUser(RoleEnum.USER);
        Ingredient verified = createIngredient(user, true, false);
        IngredientRequest request = createRequest("Updated Name", null);

        when(ingredientRepository.findById(verified.getId())).thenReturn(Optional.of(verified));

        assertThatThrownBy(() -> ingredientService.update(user, verified.getId(), request))
                .isInstanceOf(AccessDeniedException.class)
                .hasMessage("This ingredient has been verified and can only be edited by an administrator");

        verify(ingredientRepository, never()).save(any());
    }

    /**
     * Verifies that editing a hidden ingredient throws {@link IllegalStateException}.
     */
    @Test
    void shouldThrowIllegalStateException_whenUpdatingHiddenIngredient() {
        User admin = createUser(RoleEnum.ADMIN);
        Ingredient hidden = createIngredient(admin, false, true);
        IngredientRequest request = createRequest("Updated Name", null);

        when(ingredientRepository.findById(hidden.getId())).thenReturn(Optional.of(hidden));

        assertThatThrownBy(() -> ingredientService.update(admin, hidden.getId(), request))
                .isInstanceOf(IllegalStateException.class)
                .hasMessage("Cannot edit a hidden ingredient");
    }

    /**
     * Verifies that soft-deleting an unverified ingredient by its owner sets hidden to true.
     */
    @Test
    void shouldSoftDeleteIngredient_whenOwnerDeletesUnverifiedIngredient() {
        User owner = createUser(RoleEnum.USER);
        Ingredient ingredient = createIngredient(owner, false, false);

        when(ingredientRepository.findById(ingredient.getId())).thenReturn(Optional.of(ingredient));

        ingredientService.delete(owner, ingredient.getId());

        assertThat(ingredient.isHidden()).isTrue();
        verify(ingredientRepository).save(ingredient);
    }

    /**
     * Verifies that a regular user cannot delete another user's ingredient.
     */
    @Test
    void shouldThrowAccessDeniedException_whenDeletingAnotherUsersIngredient() {
        User owner = createUser(RoleEnum.USER);
        User otherUser = createUser(RoleEnum.USER);
        Ingredient ingredient = createIngredient(owner, false, false);

        when(ingredientRepository.findById(ingredient.getId())).thenReturn(Optional.of(ingredient));

        assertThatThrownBy(() -> ingredientService.delete(otherUser, ingredient.getId()))
                .isInstanceOf(AccessDeniedException.class)
                .hasMessage("You can only delete your own ingredients");

        verify(ingredientRepository, never()).save(any());
    }

    /**
     * Verifies that an administrator can verify an existing ingredient.
     */
    @Test
    void shouldVerifyIngredient_whenRequestedByAdmin() {
        User admin = createUser(RoleEnum.ADMIN);
        Ingredient ingredient = createIngredient(createUser(RoleEnum.USER), false, false);

        when(ingredientRepository.findById(ingredient.getId())).thenReturn(Optional.of(ingredient));
        when(ingredientRepository.save(ingredient)).thenReturn(ingredient);

        IngredientResponse response = ingredientService.verify(admin, ingredient.getId());

        assertThat(response.isVerified()).isTrue();
        verify(ingredientRepository).save(ingredient);
    }

    /**
     * Verifies that a non-administrator receives {@link AccessDeniedException} when verifying an ingredient.
     */
    @Test
    void shouldThrowAccessDeniedException_whenNonAdminVerifiesIngredient() {
        User regularUser = createUser(RoleEnum.USER);

        assertThatThrownBy(() -> ingredientService.verify(regularUser, UUID.randomUUID()))
                .isInstanceOf(AccessDeniedException.class)
                .hasMessage("Only administrators can verify ingredients");

        verifyNoInteractions(ingredientRepository);
    }

    /**
     * Verifies that verifying a non-existent ingredient throws {@link ResourceNotFoundException}.
     */
    @Test
    void shouldThrowResourceNotFoundException_whenVerifyingMissingIngredient() {
        User admin = createUser(RoleEnum.ADMIN);
        UUID missingId = UUID.randomUUID();

        when(ingredientRepository.findById(missingId)).thenReturn(Optional.empty());

        assertThatThrownBy(() -> ingredientService.verify(admin, missingId))
                .isInstanceOf(ResourceNotFoundException.class)
                .hasMessage("Ingredient not found");
    }

    /**
     * Verifies that an administrator receives the list of hidden ingredients.
     */
    @Test
    void shouldReturnHiddenIngredients_whenRequestedByAdmin() {
        User admin = createUser(RoleEnum.ADMIN);
        Ingredient hidden = createIngredient(createUser(RoleEnum.USER), false, true);

        when(ingredientRepository.findAllByHiddenTrueOrderByNameAsc()).thenReturn(List.of(hidden));

        List<IngredientResponse> response = ingredientService.getHiddenIngredients(admin);

        assertThat(response).hasSize(1);
        assertThat(response.get(0).getId()).isEqualTo(hidden.getId());
    }

    /**
     * Verifies that a regular user cannot browse hidden ingredients.
     */
    @Test
    void shouldThrowAccessDeniedException_whenNonAdminBrowsesHiddenIngredients() {
        User regularUser = createUser(RoleEnum.USER);

        assertThatThrownBy(() -> ingredientService.getHiddenIngredients(regularUser))
                .isInstanceOf(AccessDeniedException.class)
                .hasMessage("Only administrators can browse hidden ingredients");

        verifyNoInteractions(ingredientRepository);
    }

    /**
     * Verifies that an administrator can restore a hidden ingredient.
     */
    @Test
    void shouldRestoreIngredient_whenRequestedByAdmin() {
        User admin = createUser(RoleEnum.ADMIN);
        Ingredient hidden = createIngredient(createUser(RoleEnum.USER), false, true);

        when(ingredientRepository.findById(hidden.getId())).thenReturn(Optional.of(hidden));
        when(ingredientRepository.save(hidden)).thenReturn(hidden);

        ingredientService.restore(admin, hidden.getId());

        assertThat(hidden.isHidden()).isFalse();
        verify(ingredientRepository).save(hidden);
    }

    /**
     * Verifies that a regular user cannot restore a hidden ingredient.
     */
    @Test
    void shouldThrowAccessDeniedException_whenNonAdminRestoresIngredient() {
        User regularUser = createUser(RoleEnum.USER);

        assertThatThrownBy(() -> ingredientService.restore(regularUser, UUID.randomUUID()))
                .isInstanceOf(AccessDeniedException.class)
                .hasMessage("Only administrators can restore hidden ingredients");

        verifyNoInteractions(ingredientRepository);
    }

    private User createUser(RoleEnum role) {
        User user = new User();
        user.setId(UUID.randomUUID());
        user.setRole(role);
        return user;
    }

    private Ingredient createIngredient(User owner, boolean verified, boolean hidden) {
        Ingredient ingredient = new Ingredient();
        ingredient.setId(UUID.randomUUID());
        ingredient.setName("Rice");
        ingredient.setUser(owner);
        ingredient.setVerified(verified);
        ingredient.setHidden(hidden);
        return ingredient;
    }

    private IngredientRequest createRequest(String name, String barcode) {
        IngredientRequest request = new IngredientRequest();
        request.setName(name);
        request.setBarcode(barcode);
        request.setCalories100g(350.0);
        request.setProtein100g(12.0);
        request.setFats100g(6.0);
        request.setCarbs100g(60.0);
        return request;
    }
}