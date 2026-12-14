package com.chrus.foodplanner.dto;

import com.chrus.foodplanner.model.enums.MacroTargetModeEnum;
import jakarta.validation.constraints.*;
import lombok.Getter;
import lombok.Setter;

/**
 * Data Transfer Object (DTO) representing the request payload for overriding
 * the automatically calculated daily nutrition targets.
 * A null calorie value keeps the calculated calorie target. Macronutrients are
 * given either as an energy split in percent or as fixed gram values, depending on the mode.
 */
@Getter @Setter
public class NutritionTargetsRequest {

    @Min(value = 800, message = "Calories must be at least 800 kcal")
    @Max(value = 6000, message = "Calories must be at most 6000 kcal")
    private Integer customCalories;

    @NotNull(message = "Macro mode is required")
    private MacroTargetModeEnum macroMode;

    @DecimalMin(value = "0.0", message = "Protein cannot be negative")
    @DecimalMax(value = "1000.0", message = "Protein must be at most 1000 g")
    private Double proteinG;

    @DecimalMin(value = "0.0", message = "Fats cannot be negative")
    @DecimalMax(value = "1000.0", message = "Fats must be at most 1000 g")
    private Double fatsG;

    @DecimalMin(value = "0.0", message = "Carbs cannot be negative")
    @DecimalMax(value = "1000.0", message = "Carbs must be at most 1000 g")
    private Double carbsG;

    @Min(value = 0, message = "Protein percent cannot be negative")
    @Max(value = 100, message = "Protein percent must be at most 100")
    private Integer proteinPercent;

    @Min(value = 0, message = "Fats percent cannot be negative")
    @Max(value = 100, message = "Fats percent must be at most 100")
    private Integer fatsPercent;

    @Min(value = 0, message = "Carbs percent cannot be negative")
    @Max(value = 100, message = "Carbs percent must be at most 100")
    private Integer carbsPercent;
}
