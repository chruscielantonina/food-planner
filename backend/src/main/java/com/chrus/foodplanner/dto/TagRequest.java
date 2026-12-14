package com.chrus.foodplanner.dto;

import com.fasterxml.jackson.annotation.JsonIgnore;
import jakarta.validation.constraints.AssertTrue;
import jakarta.validation.constraints.Size;
import lombok.Data;

@Data
public class TagRequest {
    @Size(min = 2, max = 30, message = "Tag name must be between 2 and 30 characters")
    private String name;

    @Size(min = 2, max = 30, message = "English tag name must be between 2 and 30 characters")
    private String nameEn;

    /**
     * At least one of the names is required: a user of the English interface may give only the English name.
     */
    @JsonIgnore
    @AssertTrue(message = "Tag name is required (Polish or English)")
    public boolean isAnyNameProvided() {
        return hasText(name) || hasText(nameEn);
    }

    /**
     * Returns the trimmed main (Polish) name, falling back to the English name when the Polish one is missing.
     */
    public String resolveName() {
        return hasText(name) ? name.trim() : nameEn.trim();
    }

    private static boolean hasText(String value) {
        return value != null && !value.isBlank();
    }
}