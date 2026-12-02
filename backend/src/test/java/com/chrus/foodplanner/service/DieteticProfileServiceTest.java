package com.chrus.foodplanner.service;

import com.chrus.foodplanner.dto.DieteticProfileRequest;
import com.chrus.foodplanner.dto.DieteticProfileResponse;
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
import java.util.List;
import java.util.Optional;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

/**
 * Unit tests for {@link DieteticProfileService}, verifying profile creation,
 * retrieval, updates, and automatic nutritional target calculation.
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
        assertThat(response.getTargetProteinG()).isEqualTo(response.getTargetCalories() * 0.30 / 4.0);
        assertThat(response.getTargetFatsG()).isEqualTo(response.getTargetCalories() * 0.25 / 9.0);
        assertThat(response.getTargetCarbsG()).isEqualTo(response.getTargetCalories() * 0.45 / 4.0);
        assertThat(response.getUpdatedAt()).isNotNull();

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