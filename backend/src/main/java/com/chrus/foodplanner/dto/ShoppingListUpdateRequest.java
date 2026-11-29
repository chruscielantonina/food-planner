package com.chrus.foodplanner.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import lombok.Data;

@Data
public class ShoppingListUpdateRequest {

    @NotBlank(message = "Shopping list name cannot be blank")
    @Size(max = 100, message = "Shopping list name cannot exceed 100 characters")
    private String name;
}