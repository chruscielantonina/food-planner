package com.chrus.foodplanner.service;

import com.chrus.foodplanner.dto.DieteticProfileRequest;
import com.chrus.foodplanner.dto.DieteticProfileResponse;
import com.chrus.foodplanner.dto.NutritionTargetsRequest;
import com.chrus.foodplanner.exception.ResourceNotFoundException;
import com.chrus.foodplanner.model.DieteticProfile;
import com.chrus.foodplanner.model.User;
import com.chrus.foodplanner.model.enums.*;
import com.chrus.foodplanner.repository.DieteticProfileRepository;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.time.LocalDate;
import java.time.Period;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.assertj.core.api.Assertions.within;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

/**
 * Unit tests for {@link DieteticProfileService}, verifying profile creation,
 * retrieval, updates, automatic nutritional target calculation and user-defined target overrides.
 */
@ExtendWith(MockitoExtension.class)
class DieteticProfileServiceTest {

    @Mock
    private DieteticProfileRepository dieteticProfileRepository;

    @InjectMocks
    private DieteticProfileService dieteticProfileService;

    /**
     * Verifies that creating a new profile calculates calorie and macronutrient targets,
     * sets the update timestamp, and saves the profile.
     */
    @Test
    void shouldCreateProfileAndCalculateTargets() {
        User user = createUser();
        DieteticProfileRequest request = createRequest();

        when(dieteticProfileRepository.existsByUser(user)).thenReturn(false);
        when(dieteticProfileRepository.save(any(DieteticProfile.class)))
                .thenAnswer(invocation -> invocation.getArgument(0));

        DieteticProfileResponse response = dieteticProfileService.create(user, request);

        assertThat(response.getHeightCm()).isEqualTo(170);
        assertThat(response.getWeightKg()).isEqualTo(65.0);
        assertThat(response.getDieteticGoal()).isEqualTo(DieteticGoalEnum.MAINTAIN);
        assertThat(response.getPreferredMealTypes())
                .containsExactly(MealTypeEnum.BREAKFAST, MealTypeEnum.LUNCH, MealTypeEnum.DINNER);
        assertThat(response.getTargetCalories()).isGreaterThan(0);
        assertThat(response.getTargetProteinG()).isEqualTo(response.getTargetCalories() * 0.20 / 4.0);
        assertThat(response.getTargetFatsG()).isEqualTo(response.getTargetCalories() * 0.30 / 9.0);
        assertThat(response.getTargetCarbsG()).isEqualTo(response.getTargetCalories() * 0.50 / 4.0);
        assertThat(response.getUpdatedAt()).isNotNull();
        assertThat(response.getCalculatedCalories()).isEqualTo(response.getTargetCalories());
        assertThat(response.getCustomCalories()).isNull();
        assertThat(response.getMacroMode()).isEqualTo(MacroTargetModeEnum.AUTO);
        assertThat(response.getProteinPercent()).isEqualTo(20);
        assertThat(response.getFatsPercent()).isEqualTo(30);
        assertThat(response.getCarbsPercent()).isEqualTo(50);

        verify(dieteticProfileRepository).save(any(DieteticProfile.class));
    }

    /**
     * Verifies that creating a second profile for the same user throws {@link IllegalStateException}.
     */
    @Test
    void shouldThrowIllegalStateException_whenProfileAlreadyExists() {
        User user = createUser();
        DieteticProfileRequest request = createRequest();

        when(dieteticProfileRepository.existsByUser(user)).thenReturn(true);

        assertThatThrownBy(() -> dieteticProfileService.create(user, request))
                .isInstanceOf(IllegalStateException.class)
                .hasMessage("Profile already exists for this user");

        verify(dieteticProfileRepository, never()).save(any());
    }

    /**
     * Verifies that retrieving an existing profile returns its mapped DTO.
     */
    @Test
    void shouldReturnMyProfile_whenProfileExists() {
        User user = createUser();
        DieteticProfile profile = new DieteticProfile();
        profile.setId(UUID.randomUUID());
        profile.setUser(user);
        profile.setHeightCm(175);
        profile.setWeightKg(70.0);
        profile.setTargetCalories(2200);

        when(dieteticProfileRepository.findByUser(user)).thenReturn(Optional.of(profile));

        DieteticProfileResponse response = dieteticProfileService.getMyProfile(user);

        assertThat(response.getId()).isEqualTo(profile.getId());
        assertThat(response.getHeightCm()).isEqualTo(175);
        assertThat(response.getWeightKg()).isEqualTo(70.0);
        assertThat(response.getTargetCalories()).isEqualTo(2200);
    }

    /**
     * Verifies that retrieving a missing profile throws {@link ResourceNotFoundException}.
     */
    @Test
    void shouldThrowResourceNotFoundException_whenGettingNonExistentProfile() {
        User user = createUser();
        when(dieteticProfileRepository.findByUser(user)).thenReturn(Optional.empty());

        assertThatThrownBy(() -> dieteticProfileService.getMyProfile(user))
                .isInstanceOf(ResourceNotFoundException.class)
                .hasMessage("Profile not found for this user");
    }

    /**
     * Verifies that updating an existing profile applies new metrics, recalculates targets,
     * and persists the updated entity.
     */
    @Test
    void shouldUpdateProfileAndRecalculateTargets() {
        User user = createUser();
        DieteticProfile existing = new DieteticProfile();
        existing.setId(UUID.randomUUID());
        existing.setUser(user);
        existing.setHeightCm(165);
        existing.setWeightKg(60.0);

        DieteticProfileRequest request = createRequest();
        request.setHeightCm(180);
        request.setWeightKg(78.0);
        request.setDieteticGoal(DieteticGoalEnum.GAIN_WEIGHT);

        when(dieteticProfileRepository.findByUser(user)).thenReturn(Optional.of(existing));
        when(dieteticProfileRepository.save(any(DieteticProfile.class)))
                .thenAnswer(invocation -> invocation.getArgument(0));

        DieteticProfileResponse response = dieteticProfileService.update(user, request);

        assertThat(response.getHeightCm()).isEqualTo(180);
        assertThat(response.getWeightKg()).isEqualTo(78.0);
        assertThat(response.getDieteticGoal()).isEqualTo(DieteticGoalEnum.GAIN_WEIGHT);
        assertThat(response.getTargetCalories()).isGreaterThan(0);
        assertThat(response.getUpdatedAt()).isNotNull();

        verify(dieteticProfileRepository).save(existing);
    }

    /**
     * Verifies that updating a missing profile throws {@link ResourceNotFoundException}.
     */
    @Test
    void shouldThrowResourceNotFoundException_whenUpdatingNonExistentProfile() {
        User user = createUser();
        DieteticProfileRequest request = createRequest();

        when(dieteticProfileRepository.findByUser(user)).thenReturn(Optional.empty());

        assertThatThrownBy(() -> dieteticProfileService.update(user, request))
                .isInstanceOf(ResourceNotFoundException.class)
                .hasMessage("Profile not found for this user");

        verify(dieteticProfileRepository, never()).save(any());
    }

    /**
     * Verifies that custom calories with a custom percentage split override the calculated targets,
     * while the calculated calorie value is still reported.
     */
    @Test
    void shouldOverrideCaloriesAndMacroSplit_whenPercentModeIsUsed() {
        User user = createUser();
        DieteticProfile profile = createProfileFromRequest(user);
        int calculated = profile.calculateCpm();

        NutritionTargetsRequest request = new NutritionTargetsRequest();
        request.setCustomCalories(2000);
        request.setMacroMode(MacroTargetModeEnum.PERCENT);
        request.setProteinPercent(25);
        request.setFatsPercent(25);
        request.setCarbsPercent(50);

        when(dieteticProfileRepository.findByUser(user)).thenReturn(Optional.of(profile));
        when(dieteticProfileRepository.save(any(DieteticProfile.class)))
                .thenAnswer(invocation -> invocation.getArgument(0));

        DieteticProfileResponse response = dieteticProfileService.updateTargets(user, request);

        assertThat(response.getTargetCalories()).isEqualTo(2000);
        assertThat(response.getCalculatedCalories()).isEqualTo(calculated);
        assertThat(response.getCustomCalories()).isEqualTo(2000);
        assertThat(response.getMacroMode()).isEqualTo(MacroTargetModeEnum.PERCENT);
        assertThat(response.getTargetProteinG()).isCloseTo(125.0, within(0.001));
        assertThat(response.getTargetFatsG()).isCloseTo(2000 * 0.25 / 9.0, within(0.001));
        assertThat(response.getTargetCarbsG()).isCloseTo(250.0, within(0.001));
        assertThat(response.getProteinPercent()).isEqualTo(25);
        assertThat(response.getFatsPercent()).isEqualTo(25);
        assertThat(response.getCarbsPercent()).isEqualTo(50);
        assertThat(response.getUpdatedAt()).isNotNull();

        verify(dieteticProfileRepository).save(profile);
    }

    /**
     * Verifies that gram values entered by the user are used directly as macronutrient targets
     * and that calories stay calculated when no custom calorie value is given.
     */
    @Test
    void shouldUseFixedGrams_whenGramsModeIsUsed() {
        User user = createUser();
        DieteticProfile profile = createProfileFromRequest(user);
        int calculated = profile.calculateCpm();

        NutritionTargetsRequest request = new NutritionTargetsRequest();
        request.setMacroMode(MacroTargetModeEnum.GRAMS);
        request.setProteinG(130.0);
        request.setFatsG(60.0);
        request.setCarbsG(180.0);

        when(dieteticProfileRepository.findByUser(user)).thenReturn(Optional.of(profile));
        when(dieteticProfileRepository.save(any(DieteticProfile.class)))
                .thenAnswer(invocation -> invocation.getArgument(0));

        DieteticProfileResponse response = dieteticProfileService.updateTargets(user, request);

        assertThat(response.getTargetCalories()).isEqualTo(calculated);
        assertThat(response.getCustomCalories()).isNull();
        assertThat(response.getMacroMode()).isEqualTo(MacroTargetModeEnum.GRAMS);
        assertThat(response.getTargetProteinG()).isEqualTo(130.0);
        assertThat(response.getTargetFatsG()).isEqualTo(60.0);
        assertThat(response.getTargetCarbsG()).isEqualTo(180.0);
        assertThat(response.getProteinPercent()).isNull();
    }

    /**
     * Verifies that a percentage split which does not sum to 100 is rejected and nothing is saved.
     */
    @Test
    void shouldThrowIllegalArgumentException_whenPercentagesDoNotSumTo100() {
        User user = createUser();
        DieteticProfile profile = createProfileFromRequest(user);

        NutritionTargetsRequest request = new NutritionTargetsRequest();
        request.setMacroMode(MacroTargetModeEnum.PERCENT);
        request.setProteinPercent(30);
        request.setFatsPercent(30);
        request.setCarbsPercent(30);

        when(dieteticProfileRepository.findByUser(user)).thenReturn(Optional.of(profile));

        assertThatThrownBy(() -> dieteticProfileService.updateTargets(user, request))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessage("Macronutrient percentages must sum to 100");

        verify(dieteticProfileRepository, never()).save(any());
    }

    /**
     * Verifies that grams mode without all three gram values is rejected.
     */
    @Test
    void shouldThrowIllegalArgumentException_whenGramsAreMissing() {
        User user = createUser();
        DieteticProfile profile = createProfileFromRequest(user);

        NutritionTargetsRequest request = new NutritionTargetsRequest();
        request.setMacroMode(MacroTargetModeEnum.GRAMS);
        request.setProteinG(120.0);

        when(dieteticProfileRepository.findByUser(user)).thenReturn(Optional.of(profile));

        assertThatThrownBy(() -> dieteticProfileService.updateTargets(user, request))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessage("Protein, fats and carbs grams are required");

        verify(dieteticProfileRepository, never()).save(any());
    }

    /**
     * Verifies that overriding targets of a missing profile throws {@link ResourceNotFoundException}.
     */
    @Test
    void shouldThrowResourceNotFoundException_whenUpdatingTargetsOfNonExistentProfile() {
        User user = createUser();
        NutritionTargetsRequest request = new NutritionTargetsRequest();
        request.setMacroMode(MacroTargetModeEnum.AUTO);

        when(dieteticProfileRepository.findByUser(user)).thenReturn(Optional.empty());

        assertThatThrownBy(() -> dieteticProfileService.updateTargets(user, request))
                .isInstanceOf(ResourceNotFoundException.class)
                .hasMessage("Profile not found for this user");
    }

    /**
     * Verifies that updating profile metrics keeps the user's overrides: custom calories stay unchanged,
     * the custom split is applied to them, and only the calculated calorie value changes.
     */
    @Test
    void shouldKeepCustomTargets_whenProfileIsUpdated() {
        User user = createUser();
        DieteticProfile profile = createProfileFromRequest(user);
        profile.setCustomCalories(1800);
        profile.setMacroMode(MacroTargetModeEnum.PERCENT);
        profile.setProteinPercent(40);
        profile.setFatsPercent(30);
        profile.setCarbsPercent(30);

        DieteticProfileRequest request = createRequest();
        request.setWeightKg(80.0);

        when(dieteticProfileRepository.findByUser(user)).thenReturn(Optional.of(profile));
        when(dieteticProfileRepository.save(any(DieteticProfile.class)))
                .thenAnswer(invocation -> invocation.getArgument(0));

        DieteticProfileResponse response = dieteticProfileService.update(user, request);

        assertThat(response.getTargetCalories()).isEqualTo(1800);
        assertThat(response.getCustomCalories()).isEqualTo(1800);
        assertThat(response.getCalculatedCalories()).isEqualTo(profile.calculateCpm());
        assertThat(response.getTargetProteinG()).isCloseTo(180.0, within(0.001));
        assertThat(response.getMacroMode()).isEqualTo(MacroTargetModeEnum.PERCENT);
    }

    /**
     * Verifies that resetting targets removes all overrides and restores the calculated values.
     */
    @Test
    void shouldRestoreCalculatedTargets_whenTargetsAreReset() {
        User user = createUser();
        DieteticProfile profile = createProfileFromRequest(user);
        profile.setCustomCalories(2500);
        profile.setMacroMode(MacroTargetModeEnum.GRAMS);
        profile.setCustomProteinG(200.0);
        profile.setCustomFatsG(80.0);
        profile.setCustomCarbsG(250.0);

        when(dieteticProfileRepository.findByUser(user)).thenReturn(Optional.of(profile));
        when(dieteticProfileRepository.save(any(DieteticProfile.class)))
                .thenAnswer(invocation -> invocation.getArgument(0));

        DieteticProfileResponse response = dieteticProfileService.resetTargets(user);

        int calculated = profile.calculateCpm();
        assertThat(response.getTargetCalories()).isEqualTo(calculated);
        assertThat(response.getCustomCalories()).isNull();
        assertThat(response.getMacroMode()).isEqualTo(MacroTargetModeEnum.AUTO);
        assertThat(response.getTargetProteinG()).isEqualTo(calculated * 0.20 / 4.0);
        assertThat(profile.getCustomProteinG()).isNull();

        verify(dieteticProfileRepository).save(profile);
    }

    /**
     * Verifies that the calculated calorie requirement is the basal metabolic rate (Mifflin-St Jeor)
     * multiplied by the physical activity level (PAL) assigned to each activity level.
     */
    @Test
    void shouldCalculateCpmWithPalMultipliers() {
        User user = createUser();
        DieteticProfile profile = createProfileFromRequest(user);
        profile.setGender(GenderEnum.FEMALE);

        int age = Period.between(user.getDateOfBirth(), LocalDate.now()).getYears();
        double bmr = 10 * 65.0 + 6.25 * 170 - 5 * age - 161;

        profile.setActivityLevel(ActivityLevelEnum.SEDENTARY);
        assertThat(profile.calculateCpm()).isEqualTo((int) Math.round(bmr * 1.4));
        profile.setActivityLevel(ActivityLevelEnum.LIGHT);
        assertThat(profile.calculateCpm()).isEqualTo((int) Math.round(bmr * 1.6));
        profile.setActivityLevel(ActivityLevelEnum.MODERATE);
        assertThat(profile.calculateCpm()).isEqualTo((int) Math.round(bmr * 1.75));
        profile.setActivityLevel(ActivityLevelEnum.HIGH);
        assertThat(profile.calculateCpm()).isEqualTo((int) Math.round(bmr * 2.0));
        profile.setActivityLevel(ActivityLevelEnum.VERY_HIGH);
        assertThat(profile.calculateCpm()).isEqualTo((int) Math.round(bmr * 2.2));
    }

    private DieteticProfile createProfileFromRequest(User user) {
        DieteticProfileRequest request = createRequest();
        DieteticProfile profile = new DieteticProfile();
        profile.setId(UUID.randomUUID());
        profile.setUser(user);
        profile.setGender(request.getGender());
        profile.setDieteticGoal(request.getDieteticGoal());
        profile.setHeightCm(request.getHeightCm());
        profile.setWeightKg(request.getWeightKg());
        profile.setActivityLevel(request.getActivityLevel());
        profile.setTrainingQuantity(request.getTrainingQuantity());
        return profile;
    }

    private User createUser() {
        User user = new User();
        user.setId(UUID.randomUUID());
        user.setDateOfBirth(LocalDate.of(1998, 5, 12));
        user.setRole(RoleEnum.USER);
        return user;
    }

    private DieteticProfileRequest createRequest() {
        DieteticProfileRequest request = new DieteticProfileRequest();
        request.setGender(GenderEnum.values()[0]);
        request.setDieteticGoal(DieteticGoalEnum.MAINTAIN);
        request.setHeightCm(170);
        request.setWeightKg(65.0);
        request.setActivityLevel(ActivityLevelEnum.values()[0]);
        request.setTrainingQuantity(TrainingQuantityEnum.values()[0]);
        request.setPreferredMealTypes(List.of(MealTypeEnum.BREAKFAST, MealTypeEnum.LUNCH, MealTypeEnum.DINNER));
        return request;
    }
}