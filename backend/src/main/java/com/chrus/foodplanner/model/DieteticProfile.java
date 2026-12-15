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

@Entity
@Table(name = "dietetic_profile")
@Getter @Setter
@NoArgsConstructor
public class DieteticProfile {

    @Id
    @GeneratedValue
    private UUID id;

    @OneToOne
    @JoinColumn(name="user_id", nullable = false, unique = true)
    @OnDelete(action = OnDeleteAction.CASCADE)
    private User user;

    @Enumerated(EnumType.STRING)
    private GenderEnum gender;

    @Enumerated(EnumType.STRING)
    @Column(name = "dietetic_goal")
    private DieteticGoalEnum dieteticGoal;

    @Column(name = "height_cm")
    private int heightCm;

    @Column(name = "weight_kg")
    private double weightKg;

    @Enumerated(EnumType.STRING)
    @Column(name = "activity_level")
    private ActivityLevelEnum activityLevel;

    @Enumerated(EnumType.STRING)
    @Column(name = "training_quantity")
    private TrainingQuantityEnum trainingQuantity;

    @ElementCollection(targetClass = MealTypeEnum.class)
    @CollectionTable(name = "dietetic_profile_preferred_meal_types",
            joinColumns = @JoinColumn(name = "dietetic_profile_id"))
    @OnDelete(action = OnDeleteAction.CASCADE)
    @Enumerated(EnumType.STRING)
    @Column(name = "meal_type")
    private List<MealTypeEnum> preferredMealTypes;

    @Column(name = "target_calories")
    private int targetCalories;

    @Column(name = "target_protein_g")
    private double targetProteinG;

    @Column(name = "target_fats_g")
    private double targetFatsG;

    @Column(name = "target_carbs_g")
    private double targetCarbsG;

    @Column(name = "calculated_calories")
    private Integer calculatedCalories;

    @Column(name = "custom_calories")
    private Integer customCalories;

    @Enumerated(EnumType.STRING)
    @Column(name = "macro_mode")
    private MacroTargetModeEnum macroMode;

    @Column(name = "custom_protein_g")
    private Double customProteinG;

    @Column(name = "custom_fats_g")
    private Double customFatsG;

    @Column(name = "custom_carbs_g")
    private Double customCarbsG;

    @Column(name = "protein_percent")
    private Integer proteinPercent;

    @Column(name = "fats_percent")
    private Integer fatsPercent;

    @Column(name = "carbs_percent")
    private Integer carbsPercent;

    @Column(name = "target_vitamin_a_mcg")
    private double targetVitaminAMcg;

    @Column(name = "target_vitamin_c_mg")
    private double targetVitaminCMg;

    @Column(name = "target_vitamin_d_mcg")
    private double targetVitaminDMcg;

    @Column(name = "target_vitamin_e_mg")
    private double targetVitaminEMg;

    @Column(name = "target_vitamin_b12_mcg")
    private double targetVitaminB12Mcg;

    @Column(name = "updated_at")
    private LocalDateTime updatedAt;


    public double calculateBmi() {
        double heightM = heightCm / 100.0;
        return weightKg / (heightM * heightM);
    }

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
