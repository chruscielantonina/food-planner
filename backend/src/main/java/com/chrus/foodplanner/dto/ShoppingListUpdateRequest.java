package com.chrus.foodplanner.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import lombok.Data;

/**
 * Data Transfer Object (DTO) representing the request payload for renaming a shopping list.
 * The products and dates of the list are not affected.
 */
@Data
public class ShoppingListUpdateRequest {

    /** New name of the list, up to 100 characters. */
    @NotBlank(message = "Shopping list name cannot be blank")
    @Size(max = 100, message = "Shopping list name cannot exceed 100 characters")
    private String name;
}