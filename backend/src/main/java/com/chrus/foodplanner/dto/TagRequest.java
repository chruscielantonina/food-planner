package com.chrus.foodplanner.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import lombok.Data;

@Data
public class TagRequest {
    @NotBlank(message = "Tag name cannot be empty")
    @Size(min = 2, max = 30, message = "Tag name must be between 2 and 30 characters")
    private String name;

    @Size(max = 30, message = "English tag name cannot exceed 30 characters")
    private String nameEn;
}