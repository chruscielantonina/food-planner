package com.chrus.foodplanner.dto;

import com.chrus.foodplanner.model.enums.MealTypeEnum;
import lombok.Builder;
import lombok.Data;

import java.time.LocalDate;
import java.time.LocalTime;
import java.util.UUID;

@Data
@Builder
public class ScheduledMealResponse {
    private UUID id;
    private UUID mealId;
    private UUID ingredientId;
    private UUID batchId;

    private String name;
    private String nameEn;
    private String unit;

    private LocalDate scheduledDate;
    private LocalTime scheduledTime;
    private MealTypeEnum mealType;

    private double servings;
    private double othersServings;
    private boolean isEaten;
    private boolean isPrepDay;
    private boolean addedInDiary;

    private boolean ingredientsChanged;

    private double calories;
    private double protein;
    private double fats;
    private double carbs;
}
