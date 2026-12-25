package com.chrus.foodplanner.service;

import com.chrus.foodplanner.dto.MealRequest;
import com.chrus.foodplanner.dto.MealResponse;
import com.chrus.foodplanner.exception.ResourceNotFoundException;
import com.chrus.foodplanner.model.*;
import com.chrus.foodplanner.model.enums.RoleEnum;
import com.chrus.foodplanner.repository.IngredientRepository;
import com.chrus.foodplanner.repository.MealRepository;
import com.chrus.foodplanner.repository.TagRepository;
import com.chrus.foodplanner.repository.UserExclusionRepository;
import com.chrus.foodplanner.repository.UserFavoriteMealRepository;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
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
 * Unit tests for {@link MealService}, verifying meal creation, ownership-based updates
 * and deletion, publishing, cloning, and filtering by tags and user exclusions.
 */
@ExtendWith(MockitoExtension.class)
class MealServiceTest {

    @Mock
    private MealRepository mealRepository;

    @Mock
    private IngredientRepository ingredientRepository;

    @Mock
    private TagRepository tagRepository;

    @Mock
    private UserExclusionRepository userExclusionRepository;

    @Mock
    private UserFavoriteMealRepository userFavoriteMealRepository;

    @InjectMocks
    private MealService mealService;

    /**
     * Verifies that a regular user creates a private meal with defaultServings defaulting to 1 when not provided.
     */
    @Test
    void shouldCreatePrivateMealWithDefaultServings_whenCreatedByRegularUser() {
        User user = createUser(RoleEnum.USER);
        MealRequest request = new MealRequest();
        request.setName("Oatmeal");
        request.setDefaultServings(null);

        when(mealRepository.save(any(Meal.class))).thenAnswer(invocation -> {
            Meal meal = invocation.getArgument(0);
            meal.setId(UUID.randomUUID());
            return meal;
        });

        MealResponse response = mealService.createMeal(request, user);

        ArgumentCaptor<Meal> captor = ArgumentCaptor.forClass(Meal.class);
        verify(mealRepository).save(captor.capture());

        Meal saved = captor.getValue();
        assertThat(saved.isPublic()).isFalse();
        assertThat(saved.getDefaultServings()).isEqualTo(1);
        assertThat(response.getName()).isEqualTo("Oatmeal");
    }

    /**
     * Verifies that an administrator creates a meal marked as public by default.
     */
    @Test
    void shouldCreatePublicMeal_whenCreatedByAdmin() {
        User admin = createUser(RoleEnum.ADMIN);
        MealRequest request = new MealRequest();
        request.setName("Grilled Chicken");
        request.setDefaultServings(2);

        when(mealRepository.save(any(Meal.class))).thenAnswer(invocation -> invocation.getArgument(0));

        mealService.createMeal(request, admin);

        ArgumentCaptor<Meal> captor = ArgumentCaptor.forClass(Meal.class);
        verify(mealRepository).save(captor.capture());
        assertThat(captor.getValue().isPublic()).isTrue();
        assertThat(captor.getValue().getDefaultServings()).isEqualTo(2);
    }

    /**
     * Verifies that another user's private meal cannot be read through removing it from favorites.
     */
    @Test
    void shouldThrowAccessDeniedException_whenRemovingAnotherUsersPrivateMealFromFavorites() {
        User owner = createUser(RoleEnum.USER);
        User otherUser = createUser(RoleEnum.USER);
        Meal meal = createMeal(owner, "Pasta", false);

        when(mealRepository.findById(meal.getId())).thenReturn(Optional.of(meal));

        assertThatThrownBy(() -> mealService.removeFavorite(meal.getId(), otherUser))
                .isInstanceOf(AccessDeniedException.class)
                .hasMessage("You do not have access to this meal");

        verify(userFavoriteMealRepository, never()).deleteByUserIdAndMealId(any(), any());
    }

    /**
     * Verifies that updating a meal belonging to another user throws {@link AccessDeniedException}.
     */
    @Test
    void shouldThrowAccessDeniedException_whenUpdatingAnotherUsersMeal() {
        User owner = createUser(RoleEnum.USER);
        User otherUser = createUser(RoleEnum.USER);
        Meal meal = createMeal(owner, "Pasta", false);

        MealRequest request = new MealRequest();
        request.setName("Hacked Pasta");

        when(mealRepository.findById(meal.getId())).thenReturn(Optional.of(meal));

        assertThatThrownBy(() -> mealService.updateMeal(meal.getId(), request, otherUser))
                .isInstanceOf(AccessDeniedException.class)
                .hasMessage("You don't have permission to edit this meal");

        verify(mealRepository, never()).save(any());
    }

    /**
     * Verifies that updating a non-existent meal throws {@link ResourceNotFoundException}.
     */
    @Test
    void shouldThrowResourceNotFoundException_whenUpdatingMissingMeal() {
        User user = createUser(RoleEnum.USER);
        UUID missingId = UUID.randomUUID();
        MealRequest request = new MealRequest();
        request.setName("Soup");

        when(mealRepository.findById(missingId)).thenReturn(Optional.empty());

        assertThatThrownBy(() -> mealService.updateMeal(missingId, request, user))
                .isInstanceOf(ResourceNotFoundException.class)
                .hasMessage("Meal not found with ID: " + missingId);
    }

    /**
     * Verifies that an administrator can delete a meal owned by another user.
     */
    @Test
    void shouldDeleteMeal_whenRequestedByAdmin() {
        User owner = createUser(RoleEnum.USER);
        User admin = createUser(RoleEnum.ADMIN);
        Meal meal = createMeal(owner, "Salad", false);

        when(mealRepository.findById(meal.getId())).thenReturn(Optional.of(meal));

        mealService.deleteMeal(meal.getId(), admin);

        verify(mealRepository).detachVariants(meal);
        verify(mealRepository).delete(meal);
    }

    /**
     * Verifies that a regular user cannot delete another user's meal.
     */
    @Test
    void shouldThrowAccessDeniedException_whenDeletingAnotherUsersMeal() {
        User owner = createUser(RoleEnum.USER);
        User otherUser = createUser(RoleEnum.USER);
        Meal meal = createMeal(owner, "Salad", false);

        when(mealRepository.findById(meal.getId())).thenReturn(Optional.of(meal));

        assertThatThrownBy(() -> mealService.deleteMeal(meal.getId(), otherUser))
                .isInstanceOf(AccessDeniedException.class)
                .hasMessage("You don't have permission to delete this meal");

        verify(mealRepository, never()).delete(any());
    }

    /**
     * Verifies that publishing a private meal by its owner sets its public flag to true.
     */
    @Test
    void shouldPublishMeal_whenRequestedByOwner() {
        User owner = createUser(RoleEnum.USER);
        Meal meal = createMeal(owner, "Smoothie", false);

        when(mealRepository.findById(meal.getId())).thenReturn(Optional.of(meal));
        when(mealRepository.save(meal)).thenReturn(meal);

        mealService.publishMeal(meal.getId(), owner);

        assertThat(meal.isPublic()).isTrue();
        verify(mealRepository).save(meal);
    }

    /**
     * Verifies that publishing another user's meal throws {@link AccessDeniedException}.
     */
    @Test
    void shouldThrowAccessDeniedException_whenPublishingAnotherUsersMeal() {
        User owner = createUser(RoleEnum.USER);
        User otherUser = createUser(RoleEnum.USER);
        Meal meal = createMeal(owner, "Smoothie", false);

        when(mealRepository.findById(meal.getId())).thenReturn(Optional.of(meal));

        assertThatThrownBy(() -> mealService.publishMeal(meal.getId(), otherUser))
                .isInstanceOf(AccessDeniedException.class)
                .hasMessage("You don't have permission to publish this meal");
    }

    /**
     * Verifies that filtering meals with exclusions enabled removes meals containing excluded ingredients.
     */
    @Test
    void shouldFilterOutMealsContainingExcludedIngredient() {
        User user = createUser(RoleEnum.USER);

        Ingredient peanuts = new Ingredient();
        peanuts.setId(UUID.randomUUID());
        peanuts.setName("Peanuts");

        Ingredient oats = new Ingredient();
        oats.setId(UUID.randomUUID());
        oats.setName("Oats");

        Meal peanutMeal = createMeal(user, "Peanut Bowl", true);
        MealIngredient mi1 = new MealIngredient();
        mi1.setIngredient(peanuts);
        mi1.setWeightG(50.0);
        peanutMeal.setIngredients(List.of(mi1));

        Meal safeMeal = createMeal(user, "Oatmeal", true);
        MealIngredient mi2 = new MealIngredient();
        mi2.setIngredient(oats);
        mi2.setWeightG(80.0);
        safeMeal.setIngredients(List.of(mi2));

        UserExclusion exclusion = new UserExclusion();
        exclusion.setUser(user);
        exclusion.setIngredient(peanuts);

        when(mealRepository.findAllAvailableForUser(user)).thenReturn(List.of(peanutMeal, safeMeal));
        when(userExclusionRepository.findAllByUser(user)).thenReturn(List.of(exclusion));

        List<MealResponse> result = mealService.filterMeals(null, true, user);

        assertThat(result).hasSize(1);
        assertThat(result.get(0).getName()).isEqualTo("Oatmeal");
    }

    /**
     * Verifies that cloning a public meal creates a private variant linked to the parent meal.
     */
    @Test
    void shouldClonePublicMealAsPrivateVariant() {
        User author = createUser(RoleEnum.ADMIN);
        User cloner = createUser(RoleEnum.USER);
        Meal baseMeal = createMeal(author, "Pancakes", true);
        baseMeal.setDefaultServings(2);

        when(mealRepository.findById(baseMeal.getId())).thenReturn(Optional.of(baseMeal));
        when(mealRepository.save(any(Meal.class))).thenAnswer(invocation -> invocation.getArgument(0));

        MealResponse cloned = mealService.cloneMeal(baseMeal.getId(), cloner);

        assertThat(cloned.getName()).isEqualTo("Pancakes");
        assertThat(cloned.getParentMealId()).isEqualTo(baseMeal.getId());
        assertThat(cloned.getDefaultServings()).isEqualTo(2);
    }

    /**
     * Verifies that creating a meal stores a trimmed English name and keeps only non-blank recipe steps in order.
     */
    @Test
    void shouldStoreEnglishNameAndOrderedRecipeSteps_whenCreatingMeal() {
        User user = createUser(RoleEnum.USER);
        MealRequest request = new MealRequest();
        request.setName("Owsianka");
        request.setNameEn("  Oatmeal  ");
        request.setRecipeSteps(java.util.Arrays.asList(" Boil milk. ", "", null, "Add oats and stir."));

        when(mealRepository.save(any(Meal.class))).thenAnswer(invocation -> invocation.getArgument(0));

        MealResponse response = mealService.createMeal(request, user);

        assertThat(response.getNameEn()).isEqualTo("Oatmeal");
        assertThat(response.getRecipeSteps()).containsExactly("Boil milk.", "Add oats and stir.");
    }

    /**
     * Verifies that a meal created with only an English name (English interface) uses it as the main name.
     */
    @Test
    void shouldUseEnglishNameAsMainName_whenPolishNameIsMissing() {
        User user = createUser(RoleEnum.USER);
        MealRequest request = new MealRequest();
        request.setName("  ");
        request.setNameEn(" Chicken curry ");

        when(mealRepository.save(any(Meal.class))).thenAnswer(invocation -> invocation.getArgument(0));

        MealResponse response = mealService.createMeal(request, user);

        assertThat(response.getName()).isEqualTo("Chicken curry");
        assertThat(response.getNameEn()).isEqualTo("Chicken curry");
    }

    /**
     * Verifies that a request without any name fails validation, while either name alone is accepted.
     */
    @Test
    void shouldRequireAtLeastOneName() {
        MealRequest request = new MealRequest();
        assertThat(request.isAnyNameProvided()).isFalse();

        request.setNameEn("Oatmeal");
        assertThat(request.isAnyNameProvided()).isTrue();

        request.setNameEn(null);
        request.setName("Owsianka");
        assertThat(request.isAnyNameProvided()).isTrue();
    }

    /**
     * Verifies that a variant copies the English name unchanged and the recipe steps of the base meal.
     */
    @Test
    void shouldCopyEnglishNameAndRecipeSteps_whenCloningMeal() {
        User author = createUser(RoleEnum.ADMIN);
        User cloner = createUser(RoleEnum.USER);
        Meal baseMeal = createMeal(author, "Naleśniki", true);
        baseMeal.setNameEn("Pancakes");
        baseMeal.setRecipeSteps(new java.util.ArrayList<>(List.of("Mix.", "Fry.")));

        when(mealRepository.findById(baseMeal.getId())).thenReturn(Optional.of(baseMeal));
        when(mealRepository.save(any(Meal.class))).thenAnswer(invocation -> invocation.getArgument(0));

        MealResponse cloned = mealService.cloneMeal(baseMeal.getId(), cloner);

        assertThat(cloned.getNameEn()).isEqualTo("Pancakes");
        assertThat(cloned.getRecipeSteps()).containsExactly("Mix.", "Fry.");
    }

    /**
     * Verifies that cloning another user's private meal throws {@link AccessDeniedException}.
     */
    @Test
    void shouldThrowAccessDeniedException_whenCloningAnotherUsersPrivateMeal() {
        User owner = createUser(RoleEnum.USER);
        User otherUser = createUser(RoleEnum.USER);
        Meal privateMeal = createMeal(owner, "Secret Recipe", false);

        when(mealRepository.findById(privateMeal.getId())).thenReturn(Optional.of(privateMeal));

        assertThatThrownBy(() -> mealService.cloneMeal(privateMeal.getId(), otherUser))
                .isInstanceOf(AccessDeniedException.class)
                .hasMessage("You don't have permission to clone this meal");
    }

    private User createUser(RoleEnum role) {
        User user = new User();
        user.setId(UUID.randomUUID());
        user.setRole(role);
        return user;
    }

    private Meal createMeal(User owner, String name, boolean isPublic) {
        Meal meal = new Meal();
        meal.setId(UUID.randomUUID());
        meal.setName(name);
        meal.setUser(owner);
        meal.setPublic(isPublic);
        meal.setDefaultServings(1);
        return meal;
    }
}