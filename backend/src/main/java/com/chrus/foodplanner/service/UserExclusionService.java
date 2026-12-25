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
import lombok.RequiredArgsConstructor;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.UUID;
import java.util.stream.Collectors;

/**
 * Service responsible for managing user dietary exclusions.
 * Each exclusion refers to exactly one ingredient or one tag that the user does not want in their meals.
 * Users can view, add and delete only their own exclusions.
 */
@Service
@RequiredArgsConstructor
public class UserExclusionService {

    /** Provides access to the exclusions of users. */
    private final UserExclusionRepository userExclusionRepository;

    /** Used to find the ingredient to exclude. */
    private final IngredientRepository ingredientRepository;

    /** Used to find the tag to exclude. */
    private final TagRepository tagRepository;

    /**
     * Creates a new dietary exclusion for the user.
     * Validates that exactly one exclusion type (ingredient or tag) is provided.
     *
     * @param currentUser the user creating the exclusion
     * @param request     the request containing either ingredientId or tagId
     * @return the newly created exclusion as a flattened response DTO
     * @throws IllegalArgumentException  if validation fails or the item is already excluded
     * @throws ResourceNotFoundException if the referenced ingredient or tag does not exist
     */
    @Transactional
    public UserExclusionResponse create(User currentUser, UserExclusionRequest request) {
        boolean hasIngredient = request.getIngredientId() != null;
        boolean hasTag = request.getTagId() != null;

        if (!hasIngredient && !hasTag) {
            throw new IllegalArgumentException("You must provide either an ingredient or a tag to exclude.");
        }
        if (hasIngredient && hasTag) {
            throw new IllegalArgumentException("You can only exclude one ingredient or tag per request.");
        }

        UserExclusion exclusion = new UserExclusion();
        exclusion.setUser(currentUser);

        if (hasIngredient) {
            if (userExclusionRepository.existsByUserAndIngredientId(currentUser, request.getIngredientId())) {
                throw new IllegalArgumentException("This ingredient is already excluded.");
            }
            Ingredient ingredient = ingredientRepository.findById(request.getIngredientId())
                    .orElseThrow(() -> new ResourceNotFoundException("Ingredient not found."));
            exclusion.setIngredient(ingredient);
        }

        if (hasTag) {
            if (userExclusionRepository.existsByUserAndTagId(currentUser, request.getTagId())) {
                throw new IllegalArgumentException("This tag is already excluded.");
            }
            Tag tag = tagRepository.findById(request.getTagId())
                    .orElseThrow(() -> new ResourceNotFoundException("Tag not found."));
            exclusion.setTag(tag);
        }

        UserExclusion saved = userExclusionRepository.save(exclusion);
        return mapToResponse(saved);
    }

    /**
     * Retrieves all dietary exclusions of the currently authenticated user.
     *
     * @param currentUser the user whose exclusions are to be fetched
     * @return a list of flattened {@link UserExclusionResponse} objects
     */
    @Transactional(readOnly = true)
    public List<UserExclusionResponse> getAllMyExclusions(User currentUser) {
        return userExclusionRepository.findAllByUser(currentUser)
                .stream()
                .map(this::mapToResponse)
                .collect(Collectors.toList());
    }

    /**
     * Converts an exclusion to a flattened response DTO; the fields of the unused type (ingredient or tag) are null.
     */
    private UserExclusionResponse mapToResponse(UserExclusion exclusion) {
        return new UserExclusionResponse(
                exclusion.getId(),
                exclusion.getUser().getId(),

                exclusion.getIngredient() != null ? exclusion.getIngredient().getId() : null,
                exclusion.getIngredient() != null ? exclusion.getIngredient().getName() : null,
                exclusion.getIngredient() != null ? exclusion.getIngredient().getNameEn() : null,

                exclusion.getTag() != null ? exclusion.getTag().getId() : null,
                exclusion.getTag() != null ? exclusion.getTag().getName() : null,
                exclusion.getTag() != null ? exclusion.getTag().getNameEn() : null
        );
    }

    /**
     * Deletes a specific dietary exclusion.
     * Ensures that users can only delete their own exclusions.
     *
     * @param currentUser the user attempting to delete the exclusion
     * @param id          the UUID of the exclusion to be deleted
     * @throws ResourceNotFoundException if the exclusion does not exist
     * @throws AccessDeniedException     if the exclusion belongs to another user
     */
    @Transactional
    public void delete(User currentUser, UUID id) {
        UserExclusion exclusion = userExclusionRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Exclusion not found."));

        if (!exclusion.getUser().getId().equals(currentUser.getId())) {
            throw new AccessDeniedException("You do not have permission to delete this exclusion.");
        }

        userExclusionRepository.delete(exclusion);
    }
}