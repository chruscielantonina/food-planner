package com.chrus.foodplanner.service;

import com.chrus.foodplanner.dto.DieteticProfileRequest;
import com.chrus.foodplanner.dto.DieteticProfileResponse;
import com.chrus.foodplanner.dto.NutritionTargetsRequest;
import com.chrus.foodplanner.exception.ResourceNotFoundException;
import com.chrus.foodplanner.model.DieteticProfile;
import com.chrus.foodplanner.model.User;
import com.chrus.foodplanner.model.enums.MacroTargetModeEnum;
import com.chrus.foodplanner.repository.DieteticProfileRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;

/**
 * Service responsible for managing user dietetic profiles.
 * Handles profile creation, updates, automatic calculation of calorie and macronutrient targets,
 * and user-defined overrides of those targets.
 */
@Service
@RequiredArgsConstructor
public class DieteticProfileService {

    /** Default share of energy from protein, used when the user has not set their own macronutrient targets. */
    static final int DEFAULT_PROTEIN_PERCENT = 20;

    /** Default share of energy from fats. */
    static final int DEFAULT_FATS_PERCENT = 30;

    /** Default share of energy from carbohydrates. */
    static final int DEFAULT_CARBS_PERCENT = 50;

    /** Energy provided by one gram of protein (kcal). */
    private static final double KCAL_PER_G_PROTEIN = 4.0;

    /** Energy provided by one gram of fat (kcal). */
    private static final double KCAL_PER_G_FAT = 9.0;

    /** Energy provided by one gram of carbohydrates (kcal). */
    private static final double KCAL_PER_G_CARBS = 4.0;

    /** Provides access to the dietetic profiles of users. */
    private final DieteticProfileRepository dieteticProfileRepository;

    /**
     * Creates a new dietetic profile for the current user and calculates nutritional targets.
     *
     * @param currentUser the user for whom the profile is being created
     * @param request     the data transfer object containing physical and lifestyle details
     * @return the created {@link DieteticProfileResponse} with calculated targets
     * @throws IllegalStateException if the user already has a profile
     */
    @Transactional
    public DieteticProfileResponse create(User currentUser, DieteticProfileRequest request) {
        if (dieteticProfileRepository.existsByUser(currentUser)) {
            throw new IllegalStateException("Profile already exists for this user");
        }

        DieteticProfile profile = new DieteticProfile();
        profile.setUser(currentUser);
        applyRequestToProfile(profile, request);
        computeAndSetTargets(profile);
        profile.setUpdatedAt(LocalDateTime.now());

        DieteticProfile saved = dieteticProfileRepository.save(profile);
        return toResponse(saved);
    }

    /**
     * Gets the dietetic profile belonging to the specified user.
     *
     * @param currentUser the currently authenticated user
     * @return the user's {@link DieteticProfileResponse}
     * @throws ResourceNotFoundException if the profile does not exist
     */
    @Transactional(readOnly = true)
    public DieteticProfileResponse getMyProfile(User currentUser) {
        DieteticProfile profile = dieteticProfileRepository.findByUser(currentUser)
                .orElseThrow(() -> new ResourceNotFoundException("Profile not found for this user"));

        return toResponse(profile);
    }

    /**
     * Updates an existing dietetic profile and recalculates nutritional targets.
     * User-defined target overrides are kept: a custom calorie value stays unchanged,
     * and a custom percentage split is applied to the new calorie target.
     *
     * @param currentUser the currently authenticated user
     * @param request     the new profile data
     * @return the updated {@link DieteticProfileResponse}
     * @throws ResourceNotFoundException if the profile does not exist
     */
    @Transactional
    public DieteticProfileResponse update(User currentUser, DieteticProfileRequest request) {
        DieteticProfile profile = dieteticProfileRepository.findByUser(currentUser)
                .orElseThrow(() -> new ResourceNotFoundException("Profile not found for this user"));

        applyRequestToProfile(profile, request);
        computeAndSetTargets(profile);
        profile.setUpdatedAt(LocalDateTime.now());

        DieteticProfile saved = dieteticProfileRepository.save(profile);
        return toResponse(saved);
    }

    /**
     * Overrides the automatically calculated calorie and macronutrient targets with user-defined values.
     * A null calorie value keeps the calculated calories. Macronutrients are set according to the mode:
     * AUTO uses the default split, PERCENT a custom energy split (must sum to 100)
     * and GRAMS fixed gram values.
     *
     * @param currentUser the currently authenticated user
     * @param request     the custom target values
     * @return the updated {@link DieteticProfileResponse} with the new effective targets
     * @throws ResourceNotFoundException if the profile does not exist
     * @throws IllegalArgumentException  if the values required by the selected mode are missing or invalid
     */
    @Transactional
    public DieteticProfileResponse updateTargets(User currentUser, NutritionTargetsRequest request) {
        DieteticProfile profile = dieteticProfileRepository.findByUser(currentUser)
                .orElseThrow(() -> new ResourceNotFoundException("Profile not found for this user"));

        profile.setCustomCalories(request.getCustomCalories());
        profile.setMacroMode(request.getMacroMode());
        profile.setCustomProteinG(null);
        profile.setCustomFatsG(null);
        profile.setCustomCarbsG(null);
        profile.setProteinPercent(null);
        profile.setFatsPercent(null);
        profile.setCarbsPercent(null);

        switch (request.getMacroMode()) {
            case PERCENT -> {
                if (request.getProteinPercent() == null || request.getFatsPercent() == null
                        || request.getCarbsPercent() == null) {
                    throw new IllegalArgumentException("Protein, fats and carbs percentages are required");
                }
                int sum = request.getProteinPercent() + request.getFatsPercent() + request.getCarbsPercent();
                if (sum != 100) {
                    throw new IllegalArgumentException("Macronutrient percentages must sum to 100");
                }
                profile.setProteinPercent(request.getProteinPercent());
                profile.setFatsPercent(request.getFatsPercent());
                profile.setCarbsPercent(request.getCarbsPercent());
            }
            case GRAMS -> {
                if (request.getProteinG() == null || request.getFatsG() == null || request.getCarbsG() == null) {
                    throw new IllegalArgumentException("Protein, fats and carbs grams are required");
                }
                profile.setCustomProteinG(request.getProteinG());
                profile.setCustomFatsG(request.getFatsG());
                profile.setCustomCarbsG(request.getCarbsG());
            }
            case AUTO -> {
            }
        }

        computeAndSetTargets(profile);
        profile.setUpdatedAt(LocalDateTime.now());

        DieteticProfile saved = dieteticProfileRepository.save(profile);
        return toResponse(saved);
    }

    /**
     * Removes all user-defined target overrides and restores the automatically calculated
     * calorie and macronutrient targets.
     *
     * @param currentUser the currently authenticated user
     * @return the updated {@link DieteticProfileResponse} with calculated targets
     * @throws ResourceNotFoundException if the profile does not exist
     */
    @Transactional
    public DieteticProfileResponse resetTargets(User currentUser) {
        DieteticProfile profile = dieteticProfileRepository.findByUser(currentUser)
                .orElseThrow(() -> new ResourceNotFoundException("Profile not found for this user"));

        profile.setCustomCalories(null);
        profile.setMacroMode(MacroTargetModeEnum.AUTO);
        profile.setCustomProteinG(null);
        profile.setCustomFatsG(null);
        profile.setCustomCarbsG(null);
        profile.setProteinPercent(null);
        profile.setFatsPercent(null);
        profile.setCarbsPercent(null);

        computeAndSetTargets(profile);
        profile.setUpdatedAt(LocalDateTime.now());

        DieteticProfile saved = dieteticProfileRepository.save(profile);
        return toResponse(saved);
    }

    /**
     * Recalculates nutritional targets after a change of the user's date of birth, because age is used
     * in the calorie formula. User-defined target overrides are kept, as in {@link #update}.
     * Does nothing if the user has no dietetic profile yet.
     *
     * @param currentUser the user whose account data has changed
     */
    @Transactional
    public void recalculateTargets(User currentUser) {
        dieteticProfileRepository.findByUser(currentUser).ifPresent(profile -> {
            computeAndSetTargets(profile);
            profile.setUpdatedAt(LocalDateTime.now());
            dieteticProfileRepository.save(profile);
        });
    }

    /** Copies the physical and lifestyle data from the request to the profile. */
    private void applyRequestToProfile(DieteticProfile profile, DieteticProfileRequest request) {
        profile.setGender(request.getGender());
        profile.setDieteticGoal(request.getDieteticGoal());
        profile.setHeightCm(request.getHeightCm());
        profile.setWeightKg(request.getWeightKg());
        profile.setActivityLevel(request.getActivityLevel());
        profile.setTrainingQuantity(request.getTrainingQuantity());
        profile.setPreferredMealTypes(request.getPreferredMealTypes());
    }

    /** Converts a {@link DieteticProfile} entity to its response DTO. */
    private DieteticProfileResponse toResponse(DieteticProfile profile) {
        return new DieteticProfileResponse(
                profile.getId(),
                profile.getGender(),
                profile.getDieteticGoal(),
                profile.getHeightCm(),
                profile.getWeightKg(),
                profile.getActivityLevel(),
                profile.getTrainingQuantity(),
                profile.getPreferredMealTypes(),
                profile.getTargetCalories(),
                profile.getTargetProteinG(),
                profile.getTargetFatsG(),
                profile.getTargetCarbsG(),
                profile.getTargetVitaminAMcg(),
                profile.getTargetVitaminCMg(),
                profile.getTargetVitaminDMcg(),
                profile.getTargetVitaminEMg(),
                profile.getTargetVitaminB12Mcg(),
                profile.getUpdatedAt(),
                profile.getCalculatedCalories() != null
                        ? profile.getCalculatedCalories()
                        : profile.getTargetCalories(),
                profile.getCustomCalories(),
                effectiveMacroMode(profile),
                responsePercent(profile, profile.getProteinPercent(), DEFAULT_PROTEIN_PERCENT),
                responsePercent(profile, profile.getFatsPercent(), DEFAULT_FATS_PERCENT),
                responsePercent(profile, profile.getCarbsPercent(), DEFAULT_CARBS_PERCENT)
        );
    }

    /** Returns the selected macronutrient mode, or AUTO for profiles without a stored one. */
    private MacroTargetModeEnum effectiveMacroMode(DieteticProfile profile) {
        return profile.getMacroMode() != null ? profile.getMacroMode() : MacroTargetModeEnum.AUTO;
    }

    /**
     * Returns the energy split percentage shown to the client: the default value in AUTO mode,
     * the stored value in PERCENT mode and null in GRAMS mode.
     */
    private Integer responsePercent(DieteticProfile profile, Integer storedPercent, int defaultPercent) {
        return switch (effectiveMacroMode(profile)) {
            case AUTO -> defaultPercent;
            case PERCENT -> storedPercent;
            case GRAMS -> null;
        };
    }

    /**
     * Calculates the effective targets: calories come from the user's override or the CPM formula,
     * macronutrients from the selected mode. Vitamin targets are always calculated.
     */
    private void computeAndSetTargets(DieteticProfile profile) {
        int calculatedCalories = profile.calculateCpm();
        profile.setCalculatedCalories(calculatedCalories);

        int calories = profile.getCustomCalories() != null ? profile.getCustomCalories() : calculatedCalories;
        profile.setTargetCalories(calories);

        switch (effectiveMacroMode(profile)) {
            case GRAMS -> {
                profile.setTargetProteinG(profile.getCustomProteinG());
                profile.setTargetFatsG(profile.getCustomFatsG());
                profile.setTargetCarbsG(profile.getCustomCarbsG());
            }
            case PERCENT -> applyEnergySplit(profile, calories,
                    profile.getProteinPercent(), profile.getFatsPercent(), profile.getCarbsPercent());
            case AUTO -> applyEnergySplit(profile, calories,
                    DEFAULT_PROTEIN_PERCENT, DEFAULT_FATS_PERCENT, DEFAULT_CARBS_PERCENT);
        }

        profile.applyVitaminTargets();
    }

    /** Sets macronutrient targets in grams by dividing the calories according to the given percentages. */
    private void applyEnergySplit(DieteticProfile profile, int calories,
                                  int proteinPercent, int fatsPercent, int carbsPercent) {
        profile.setTargetProteinG(calories * (proteinPercent / 100.0) / KCAL_PER_G_PROTEIN);
        profile.setTargetFatsG(calories * (fatsPercent / 100.0) / KCAL_PER_G_FAT);
        profile.setTargetCarbsG(calories * (carbsPercent / 100.0) / KCAL_PER_G_CARBS);
    }
}