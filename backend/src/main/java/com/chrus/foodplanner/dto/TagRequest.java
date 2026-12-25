package com.chrus.foodplanner.dto;

import com.fasterxml.jackson.annotation.JsonIgnore;
import jakarta.validation.constraints.AssertTrue;
import jakarta.validation.constraints.Size;
import lombok.Data;

/**
 * Data Transfer Object (DTO) representing the request payload for creating or updating a tag.
 * At least one of the names, Polish or English, is required.
 */
@Data
public class TagRequest {

    /** Main (Polish) name. Optional when the English name is given. */
    @Size(min = 2, max = 30, message = "Tag name must be between 2 and 30 characters")
    private String name;

    /** English name. Optional when the Polish name is given. */
    @Size(min = 2, max = 30, message = "English tag name must be between 2 and 30 characters")
    private String nameEn;

    /**
     * Checks whether at least one of the names was provided. A user of the English interface may give only
     * the English name.
     *
     * @return true if the Polish or English name is not blank
     */
    @JsonIgnore
    @AssertTrue(message = "Tag name is required (Polish or English)")
    public boolean isAnyNameProvided() {
        return hasText(name) || hasText(nameEn);
    }

    /**
     * Returns the trimmed main (Polish) name, falling back to the English name when the Polish one is missing.
     *
     * @return the name to be saved as the main one
     */
    public String resolveName() {
        return hasText(name) ? name.trim() : nameEn.trim();
    }

    /**
     * Checks whether the text contains anything other than whitespace.
     *
     * @param value the text to check
     * @return true if the text is neither null nor blank
     */
    private static boolean hasText(String value) {
        return value != null && !value.isBlank();
    }
}