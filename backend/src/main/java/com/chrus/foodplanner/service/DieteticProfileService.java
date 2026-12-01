package com.chrus.foodplanner.service;

import com.chrus.foodplanner.dto.DieteticProfileRequest;
import com.chrus.foodplanner.dto.DieteticProfileResponse;
import com.chrus.foodplanner.exception.ResourceNotFoundException;
import com.chrus.foodplanner.model.DieteticProfile;
import com.chrus.foodplanner.model.User;
import com.chrus.foodplanner.repository.DieteticProfileRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;

/**
 * Service responsible for managing user dietetic profiles.
 * Handles profile creation, updates, and automatic calculation of macronutrient targets.
 */
@Service
@RequiredArgsConstructor
public class DieteticProfileService {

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

    private void applyRequestToProfile(DieteticProfile profile, DieteticProfileRequest request) {
        profile.setGender(request.getGender());
        profile.setDieteticGoal(request.getDieteticGoal());
        profile.setHeightCm(request.getHeightCm());
        profile.setWeightKg(request.getWeightKg());
        profile.setActivityLevel(request.getActivityLevel());
        profile.setTrainingQuantity(request.getTrainingQuantity());
        profile.setPreferredMealTypes(request.getPreferredMealTypes());
    }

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
                profile.getUpdatedAt()
        );
    }

    private void computeAndSetTargets(DieteticProfile profile) {
        int calories = profile.calculateCpm();
        profile.setTargetCalories(calories);

        double proteinCalories = calories * 0.30;
        double fatCalories = calories * 0.25;
        double carbsCalories = calories * 0.45;

        profile.setTargetProteinG(proteinCalories / 4);
        profile.setTargetFatsG(fatCalories / 9);
        profile.setTargetCarbsG(carbsCalories / 4);

        profile.applyVitaminTargets();
    }
}