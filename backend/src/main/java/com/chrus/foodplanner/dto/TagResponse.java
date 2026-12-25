package com.chrus.foodplanner.dto;

import lombok.AllArgsConstructor;
import lombok.Data;

import java.util.UUID;

/**
 * Data Transfer Object (DTO) representing a tag returned to the client.
 * It contains both language versions of the name, so the client can show the one that matches the interface language.
 */
@Data
@AllArgsConstructor
public class TagResponse {

    /** Unique identifier of the tag. */
    private UUID id;

    /** Main name of the tag, usually in Polish. */
    private String name;

    /** English name of the tag. Null when it was not provided. */
    private String nameEn;
}