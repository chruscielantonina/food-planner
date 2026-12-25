package com.chrus.foodplanner.model;

import com.chrus.foodplanner.model.enums.*;
import jakarta.persistence.*;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;
import org.hibernate.annotations.OnDelete;
import org.hibernate.annotations.OnDeleteAction;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.Period;
import java.util.List;
import java.util.UUID;

/**
 * Entity representing the dietetic profile of a user. It stores body measurements, activity level and dietary
 * goal, together with the daily calorie, macronutrient and vitamin targets based on them. The calculated calorie
 * and macronutrient targets can be replaced with the user's own values, while vitamin targets always follow the
 * nutrition norms.
 */
@Entity
@Table(name = "dietetic_profile")
@Getter @Setter
@NoArgsConstructor
public class DieteticProfile {

    /** Unique identifier of the profile, generated automatically. */
    @Id
    @GeneratedValue
    private UUID id;

    /** Owner of the profile. Each user can have only one profile. */
    @OneToOne
    @JoinColumn(name="user_id", nullable = false, unique = true)
    @OnDelete(action = OnDeleteAction.CASCADE)
    private User user;

    /** Gender of the user, used in the calorie formula and vitamin targets. */
    @Enumerated(EnumType.STRING)
    private GenderEnum gender;

    /** Dietary goal: losing, maintaining or gaining weight. */
    @Enumerated(EnumType.STRING)
    @Column(name = "dietetic_goal")
    private DieteticGoalEnum dieteticGoal;

    /** Height in centimeters. */
    @Column(name = "height_cm")
    private int heightCm;

    /** Body weight in kilograms. */
    @Column(name = "weight_kg")
    private double weightKg;

    /** Physical activity level, used as a multiplier of the basal metabolic rate. */
    @Enumerated(EnumType.STRING)
    @Column(name = "activity_level")
    private ActivityLevelEnum activityLevel;

    /** Number of trainings per week. It is stored for information only and does not affect the calculated targets. */
    @Enumerated(EnumType.STRING)
    @Column(name = "training_quantity")
    private TrainingQuantityEnum trainingQuantity;

    /** Types of meals the user usually eats during the day. */
    @ElementCollection(targetClass = MealTypeEnum.class)
    @CollectionTable(name = "dietetic_profile_preferred_meal_types",
            joinColumns = @JoinColumn(name = "dietetic_profile_id"))
    @OnDelete(action = OnDeleteAction.CASCADE)
    @Enumerated(EnumType.STRING)
    @Column(name = "meal_type")
    private List<MealTypeEnum> preferredMealTypes;

    /** Effective daily calorie target in kcal, either calculated or set by the user. */
    @Column(name = "target_calories")
    private int targetCalories;

    /** Effective daily protein target in grams. */
    @Column(name = "target_protein_g")
    private double targetProteinG;

    /** Effective daily fat target in grams. */
    @Column(name = "target_fats_g")
    private double targetFatsG;

    /** Effective daily carbohydrate target in grams. */
    @Column(name = "target_carbs_g")
    private double targetCarbsG;

    /** Daily calorie requirement in kcal calculated from the profile, kept even when the user sets their own value. */
    @Column(name = "calculated_calories")
    private Integer calculatedCalories;

    /** Daily calorie target in kcal entered by the user. Null when the calculated value is used. */
    @Column(name = "custom_calories")
    private Integer customCalories;

    /** Way of determining the macronutrient targets. Null is treated as {@link MacroTargetModeEnum#AUTO}. */
    @Enumerated(EnumType.STRING)
    @Column(name = "macro_mode")
    private MacroTargetModeEnum macroMode;

    /** Protein target in grams entered by the user. Set only in the GRAMS mode. */
    @Column(name = "custom_protein_g")
    private Double customProteinG;

    /** Fat target in grams entered by the user. Set only in the GRAMS mode. */
    @Column(name = "custom_fats_g")
    private Double customFatsG;

    /** Carbohydrate target in grams entered by the user. Set only in the GRAMS mode. */
    @Column(name = "custom_carbs_g")
    private Double customCarbsG;

    /** Percentage of energy from protein. Set only in the PERCENT mode. */
    @Column(name = "protein_percent")
    private Integer proteinPercent;

    /** Percentage of energy from fats. Set only in the PERCENT mode. */
    @Column(name = "fats_percent")
    private Integer fatsPercent;

    /** Percentage of energy from carbohydrates. Set only in the PERCENT mode. */
    @Column(name = "carbs_percent")
    private Integer carbsPercent;

    /** Daily vitamin A target in micrograms. */
    @Column(name = "target_vitamin_a_mcg")
    private double targetVitaminAMcg;

    /** Daily vitamin C target in milligrams. */
    @Column(name = "target_vitamin_c_mg")
    private double targetVitaminCMg;

    /** Daily vitamin D target in micrograms. */
    @Column(name = "target_vitamin_d_mcg")
    private double targetVitaminDMcg;

    /** Daily vitamin E target in milligrams. */
    @Column(name = "target_vitamin_e_mg")
    private double targetVitaminEMg;

    /** Daily vitamin B12 target in micrograms. */
    @Column(name = "target_vitamin_b12_mcg")
    private double targetVitaminB12Mcg;

    /** Date and time of the last change to the profile. */
    @Column(name = "updated_at")
    private LocalDateTime updatedAt;


    /**
     * Calculates the body mass index (BMI) from the current height and weight.
     *
     * @return the BMI value in kg/m²
     */
    public double calculateBmi() {
        double heightM = heightCm / 100.0;
        return weightKg / (heightM * heightM);
    }

    /**
     * Calculates the total daily calorie requirement (CPM) of the user. The basal metabolic rate comes from the
     * Mifflin-St Jeor equation and is multiplied by the physical activity level. The result is then lowered or
     * raised by 300 kcal when the goal is to lose or gain weight.
     *
     * @return the daily calorie requirement in kcal, rounded to the nearest integer
     */
    public int calculateCpm() {
        int age = Period.between(user.getDateOfBirth(), LocalDate.now()).getYears();

        double bmr = (gender == GenderEnum.MALE)
                ? 10 * weightKg + 6.25 * heightCm - 5 * age + 5
                : 10 * weightKg + 6.25 * heightCm - 5 * age - 161;

        // Physical activity level (PAL) values used in the Polish population nutrition norms
        double activityMultiplier = switch (activityLevel) {
            case SEDENTARY -> 1.4;
            case LIGHT -> 1.6;
            case MODERATE -> 1.75;
            case HIGH -> 2.0;
            case VERY_HIGH -> 2.2;
        };

        double tdee = bmr * activityMultiplier;

        return switch (dieteticGoal) {
            case LOSE_WEIGHT -> (int) Math.round(tdee - 300);
            case GAIN_WEIGHT -> (int) Math.round(tdee + 300);
            case MAINTAIN -> (int) Math.round(tdee);
        };
    }

    /**
     * Sets daily vitamin targets for adults according to the Polish population nutrition norms
     * (NIZP PZH-PIB, 2024): vitamins A, C and B12 at the RDA level, vitamins D and E at the AI level.
     */
    public void applyVitaminTargets() {
        boolean isMale = this.getGender() == GenderEnum.MALE;

        this.setTargetVitaminAMcg(isMale ? 900 : 700);
        this.setTargetVitaminCMg(isMale ? 90 : 75);
        this.setTargetVitaminDMcg(15);
        this.setTargetVitaminEMg(isMale ? 10 : 8);
        this.setTargetVitaminB12Mcg(2.4);
    }
}
