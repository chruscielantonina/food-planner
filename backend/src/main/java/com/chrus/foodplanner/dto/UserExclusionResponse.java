package com.chrus.foodplanner.dto;

import lombok.AllArgsConstructor;
import lombok.Data;

import java.util.UUID;

/**
 * Data Transfer Object (DTO) representing a dietary exclusion returned to the client.
 * It contains the names of the excluded ingredient or tag, so the client can display them without additional requests.
 * Only one of these two groups of fields is filled in, and the other one is null.
 */
@Data
@AllArgsConstructor
public class UserExclusionResponse {

    /** Unique identifier of the exclusion. */
    private UUID id;

    /** ID of the user who set the exclusion. */
    private UUID userId;

    /** ID of the excluded ingredient. */
    private UUID ingredientId;

    /** Main name of the excluded ingredient. */
    private String ingredientName;

    /** English name of the excluded ingredient. */
    private String ingredientNameEn;

    /** ID of the excluded tag. */
    private UUID tagId;

    /** Main name of the excluded tag. */
    private String tagName;

    /** English name of the excluded tag. */
    private String tagNameEn;
}