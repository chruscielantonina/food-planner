package com.chrus.foodplanner.service;

import com.chrus.foodplanner.dto.UserExclusionRequest;
import com.chrus.foodplanner.dto.UserExclusionResponse;
import com.chrus.foodplanner.exception.ResourceNotFoundException;
import com.chrus.foodplanner.model.Ingredient;
import com.chrus.foodplanner.model.Tag;
import com.chrus.foodplanner.model.User;
import com.chrus.foodplanner.model.UserExclusion;
import com.chrus.foodplanner.repository.IngredientRepository;
import com.chrus.foodplanner.repository.TagRepository;
import com.chrus.foodplanner.repository.UserExclusionRepository;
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
 * Unit tests for {@link UserExclusionService}, verifying creation, listing,
 * duplicate prevention, and ownership-enforced deletion of dietary exclusions.
 */
@ExtendWith(MockitoExtension.class)
class UserExclusionServiceTest {

    @Mock
    private UserExclusionRepository userExclusionRepository;

    @Mock
    private IngredientRepository ingredientRepository;

    @Mock
    private TagRepository tagRepository;

    @InjectMocks
    private UserExclusionService userExclusionService;

    /**
     * Verifies that creating an ingredient exclusion persists it and returns a flattened DTO.
     */
    @Test
    void shouldCreateIngredientExclusion() {
        User user = createUser();
        Ingredient ingredient = new Ingredient();
        ingredient.setId(UUID.randomUUID());
        ingredient.setName("Peanuts");

        UserExclusionRequest request = new UserExclusionRequest();
        request.setIngredientId(ingredient.getId());

        when(userExclusionRepository.existsByUserAndIngredientId(user, ingredient.getId())).thenReturn(false);
        when(ingredientRepository.findById(ingredient.getId())).thenReturn(Optional.of(ingredient));
        when(userExclusionRepository.save(any(UserExclusion.class))).thenAnswer(invocation -> {
            UserExclusion saved = invocation.getArgument(0);
            saved.setId(UUID.randomUUID());
            return saved;
        });

        UserExclusionResponse response = userExclusionService.create(user, request);

        assertThat(response.getId()).isNotNull();
        assertThat(response.getUserId()).isEqualTo(user.getId());
        assertThat(response.getIngredientId()).isEqualTo(ingredient.getId());
        assertThat(response.getIngredientName()).isEqualTo("Peanuts");
        assertThat(response.getTagId()).isNull();
    }

    /**
     * Verifies that creating a tag exclusion persists it and returns a flattened DTO.
     */
    @Test
    void shouldCreateTagExclusion() {
        User user = createUser();
        Tag tag = new Tag();
        tag.setId(UUID.randomUUID());
        tag.setName("gluten");

        UserExclusionRequest request = new UserExclusionRequest();
        request.setTagId(tag.getId());

        when(userExclusionRepository.existsByUserAndTagId(user, tag.getId())).thenReturn(false);
        when(tagRepository.findById(tag.getId())).thenReturn(Optional.of(tag));
        when(userExclusionRepository.save(any(UserExclusion.class))).thenAnswer(invocation -> {
            UserExclusion saved = invocation.getArgument(0);
            saved.setId(UUID.randomUUID());
            return saved;
        });

        UserExclusionResponse response = userExclusionService.create(user, request);

        assertThat(response.getTagId()).isEqualTo(tag.getId());
        assertThat(response.getTagName()).isEqualTo("gluten");
        assertThat(response.getIngredientId()).isNull();
    }

    /**
     * Verifies that omitting both ingredientId and tagId throws {@link IllegalArgumentException}.
     */
    @Test
    void shouldThrowIllegalArgumentException_whenNeitherIngredientNorTagProvided() {
        User user = createUser();
        UserExclusionRequest request = new UserExclusionRequest();

        assertThatThrownBy(() -> userExclusionService.create(user, request))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessage("You must provide either an ingredient or a tag to exclude.");

        verifyNoInteractions(userExclusionRepository);
    }

    /**
     * Verifies that providing both ingredientId and tagId throws {@link IllegalArgumentException}.
     */
    @Test
    void shouldThrowIllegalArgumentException_whenBothIngredientAndTagProvided() {
        User user = createUser();
        UserExclusionRequest request = new UserExclusionRequest();
        request.setIngredientId(UUID.randomUUID());
        request.setTagId(UUID.randomUUID());

        assertThatThrownBy(() -> userExclusionService.create(user, request))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessage("You can only exclude one ingredient or tag per request.");

        verifyNoInteractions(userExclusionRepository);
    }

    /**
     * Verifies that excluding an already excluded ingredient throws {@link IllegalArgumentException}.
     */
    @Test
    void shouldThrowIllegalArgumentException_whenIngredientAlreadyExcluded() {
        User user = createUser();
        UUID ingredientId = UUID.randomUUID();
        UserExclusionRequest request = new UserExclusionRequest();
        request.setIngredientId(ingredientId);

        when(userExclusionRepository.existsByUserAndIngredientId(user, ingredientId)).thenReturn(true);

        assertThatThrownBy(() -> userExclusionService.create(user, request))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessage("This ingredient is already excluded.");

        verify(userExclusionRepository, never()).save(any());
    }

    /**
     * Verifies that excluding a non-existent ingredient throws {@link ResourceNotFoundException}.
     */
    @Test
    void shouldThrowResourceNotFoundException_whenIngredientDoesNotExist() {
        User user = createUser();
        UUID missingId = UUID.randomUUID();
        UserExclusionRequest request = new UserExclusionRequest();
        request.setIngredientId(missingId);

        when(userExclusionRepository.existsByUserAndIngredientId(user, missingId)).thenReturn(false);
        when(ingredientRepository.findById(missingId)).thenReturn(Optional.empty());

        assertThatThrownBy(() -> userExclusionService.create(user, request))
                .isInstanceOf(ResourceNotFoundException.class)
                .hasMessage("Ingredient not found.");
    }

    /**
     * Verifies that excluding a non-existent tag throws {@link ResourceNotFoundException}.
     */
    @Test
    void shouldThrowResourceNotFoundException_whenTagDoesNotExist() {
        User user = createUser();
        UUID missingId = UUID.randomUUID();
        UserExclusionRequest request = new UserExclusionRequest();
        request.setTagId(missingId);

        when(userExclusionRepository.existsByUserAndTagId(user, missingId)).thenReturn(false);
        when(tagRepository.findById(missingId)).thenReturn(Optional.empty());

        assertThatThrownBy(() -> userExclusionService.create(user, request))
                .isInstanceOf(ResourceNotFoundException.class)
                .hasMessage("Tag not found.");
    }

    /**
     * Verifies that all exclusions belonging to the user are returned as mapped DTOs.
     */
    @Test
    void shouldReturnAllMyExclusions() {
        User user = createUser();
        Tag tag = new Tag();
        tag.setId(UUID.randomUUID());
        tag.setName("lactose");

        UserExclusion exclusion = new UserExclusion();
        exclusion.setId(UUID.randomUUID());
        exclusion.setUser(user);
        exclusion.setTag(tag);

        when(userExclusionRepository.findAllByUser(user)).thenReturn(List.of(exclusion));

        List<UserExclusionResponse> result = userExclusionService.getAllMyExclusions(user);

        assertThat(result).hasSize(1);
        assertThat(result.get(0).getTagName()).isEqualTo("lactose");
    }

    /**
     * Verifies that a user can delete their own exclusion.
     */
    @Test
    void shouldDeleteOwnExclusion() {
        User user = createUser();
        UserExclusion exclusion = new UserExclusion();
        exclusion.setId(UUID.randomUUID());
        exclusion.setUser(user);

        when(userExclusionRepository.findById(exclusion.getId())).thenReturn(Optional.of(exclusion));

        userExclusionService.delete(user, exclusion.getId());

        verify(userExclusionRepository).delete(exclusion);
    }

    /**
     * Verifies that deleting a non-existent exclusion throws {@link ResourceNotFoundException}.
     */
    @Test
    void shouldThrowResourceNotFoundException_whenDeletingMissingExclusion() {
        User user = createUser();
        UUID missingId = UUID.randomUUID();

        when(userExclusionRepository.findById(missingId)).thenReturn(Optional.empty());

        assertThatThrownBy(() -> userExclusionService.delete(user, missingId))
                .isInstanceOf(ResourceNotFoundException.class)
                .hasMessage("Exclusion not found.");

        verify(userExclusionRepository, never()).delete(any());
    }

    /**
     * Verifies that attempting to delete another user's exclusion throws {@link AccessDeniedException}.
     */
    @Test
    void shouldThrowAccessDeniedException_whenDeletingAnotherUsersExclusion() {
        User owner = createUser();
        User otherUser = createUser();
        UserExclusion exclusion = new UserExclusion();
        exclusion.setId(UUID.randomUUID());
        exclusion.setUser(owner);

        when(userExclusionRepository.findById(exclusion.getId())).thenReturn(Optional.of(exclusion));

        assertThatThrownBy(() -> userExclusionService.delete(otherUser, exclusion.getId()))
                .isInstanceOf(AccessDeniedException.class)
                .hasMessage("You do not have permission to delete this exclusion.");

        verify(userExclusionRepository, never()).delete(any());
    }

    private User createUser() {
        User user = new User();
        user.setId(UUID.randomUUID());
        return user;
    }
}