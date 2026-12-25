package com.chrus.foodplanner.dto;

import lombok.Data;

import java.util.UUID;

/**
 * Data Transfer Object (DTO) representing the request payload for adding a dietary exclusion.
 * The client provides the ID of either an ingredient or a tag, but not both.
 */
@Data
public class UserExclusionRequest {

    /** ID of the ingredient to exclude. Null when a tag is excluded. */
    private UUID ingredientId;

    /** ID of the tag to exclude. Null when an ingredient is excluded. */
    private UUID tagId;
}
