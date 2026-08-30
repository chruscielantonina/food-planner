package com.chrus.foodplanner.service;

import com.chrus.foodplanner.dto.DieteticProfileRequest;
import com.chrus.foodplanner.dto.DieteticProfileResponse;
import com.chrus.foodplanner.model.DieteticProfile;
import com.chrus.foodplanner.model.User;
import com.chrus.foodplanner.repository.DieteticProfileRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;

import java.time.LocalDateTime;

@Service
@RequiredArgsConstructor
public class DieteticProfileService {

    private final DieteticProfileRepository dieteticProfileRepository;

    public DieteticProfileResponse create(User currentUser, DieteticProfileRequest request) {
        if (dieteticProfileRepository.existsByUser(currentUser)) {
            throw new IllegalStateException("Profile already exists for this user");
        }

        DieteticProfile profile = new DieteticProfile();
        profile.setUser(currentUser);
        applyRequestToProfile(profile, request);

        DieteticProfile saved = dieteticProfileRepository.save(profile);
        return toResponse(saved);
    }

    public DieteticProfileResponse getMyProfile(User currentUser) {
        DieteticProfile profile = dieteticProfileRepository.findByUser(currentUser)
                .orElseThrow(() -> new IllegalStateException("Profile not found for this user"));

        return toResponse(profile);
    }

    public DieteticProfileResponse update(User currentUser, DieteticProfileRequest request) {
        DieteticProfile profile = dieteticProfileRepository.findByUser(currentUser)
                .orElseThrow(() -> new IllegalStateException("Profile not found for this user"));

        applyRequestToProfile(profile, request);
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
        // targetCalories i pozostałe target* pola - do uzupełnienia,
        // gdy dopiszemy calculateCpm()/calculateBmi()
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
                profile.getUpdatedAt()
        );
    }

}
