package com.chrus.foodplanner.controller;

import com.chrus.foodplanner.dto.DieteticProfileResponse;
import com.chrus.foodplanner.exception.GlobalExceptionHandler;
import com.chrus.foodplanner.exception.ResourceNotFoundException;
import com.chrus.foodplanner.model.User;
import com.chrus.foodplanner.model.enums.*;
import com.chrus.foodplanner.service.DieteticProfileService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.core.MethodParameter;
import org.springframework.http.MediaType;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import org.springframework.web.bind.support.WebDataBinderFactory;
import org.springframework.web.context.request.NativeWebRequest;
import org.springframework.web.method.support.HandlerMethodArgumentResolver;
import org.springframework.web.method.support.ModelAndViewContainer;

import java.time.LocalDateTime;
import java.util.List;
import java.util.UUID;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

/**
 * Web layer tests for {@link DieteticProfileController}, verifying HTTP routing,
 * DTO validation constraints, and error handling via {@link GlobalExceptionHandler}.
 */
@ExtendWith(MockitoExtension.class)
class DieteticProfileControllerTest {

    @Mock
    private DieteticProfileService dieteticProfileService;

    private MockMvc mockMvc;
    private User authenticatedUser;

    @BeforeEach
    void setUp() {
        authenticatedUser = new User();
        authenticatedUser.setId(UUID.randomUUID());
        authenticatedUser.setEmail("anna@example.com");
        authenticatedUser.setRole(RoleEnum.USER);

        mockMvc = MockMvcBuilders.standaloneSetup(new DieteticProfileController(dieteticProfileService))
                .setControllerAdvice(new GlobalExceptionHandler())
                .setCustomArgumentResolvers(new HandlerMethodArgumentResolver() {
                    @Override
                    public boolean supportsParameter(MethodParameter parameter) {
                        return parameter.hasParameterAnnotation(AuthenticationPrincipal.class);
                    }

                    @Override
                    public Object resolveArgument(
                            MethodParameter parameter,
                            ModelAndViewContainer mavContainer,
                            NativeWebRequest webRequest,
                            WebDataBinderFactory binderFactory) {
                        return authenticatedUser;
                    }
                })
                .build();
    }

    /**
     * Verifies that POST /api/profile returns 200 OK with the created profile when payload is valid.
     */
    @Test
    void shouldCreateProfile_whenRequestIsValid() throws Exception {
        DieteticProfileResponse response = createSampleResponse();
        when(dieteticProfileService.create(eq(authenticatedUser), any())).thenReturn(response);

        mockMvc.perform(post("/api/profile")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(validProfileJson()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.heightCm").value(170))
                .andExpect(jsonPath("$.weightKg").value(65.0))
                .andExpect(jsonPath("$.targetCalories").value(2100));
    }

    /**
     * Verifies that POST /api/profile returns 400 Bad Request when DTO validation fails
     * (e.g., weight below minimum allowed 30 kg).
     */
    @Test
    void shouldReturnBadRequest_whenCreateProfilePayloadIsInvalid() throws Exception {
        String invalidJson = """
                {
                  "gender": "%s",
                  "dieteticGoal": "MAINTAIN",
                  "heightCm": 170,
                  "weightKg": 10.0,
                  "activityLevel": "%s",
                  "trainingQuantity": "%s"
                }
                """.formatted(
                GenderEnum.values()[0].name(),
                ActivityLevelEnum.values()[0].name(),
                TrainingQuantityEnum.values()[0].name()
        );

        mockMvc.perform(post("/api/profile")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(invalidJson))
                .andExpect(status().isBadRequest());

        verifyNoInteractions(dieteticProfileService);
    }

    /**
     * Verifies that POST /api/profile returns 400 Bad Request with ProblemDetail
     * when the user already has a dietetic profile.
     */
    @Test
    void shouldReturnBadRequestProblemDetail_whenProfileAlreadyExists() throws Exception {
        when(dieteticProfileService.create(eq(authenticatedUser), any()))
                .thenThrow(new IllegalStateException("Profile already exists for this user"));

        mockMvc.perform(post("/api/profile")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(validProfileJson()))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.title").value("Bad Request"))
                .andExpect(jsonPath("$.detail").value("Profile already exists for this user"));
    }

    /**
     * Verifies that GET /api/profile/me returns 200 OK with the user's dietetic profile.
     */
    @Test
    void shouldReturnMyProfile_whenProfileExists() throws Exception {
        DieteticProfileResponse response = createSampleResponse();
        when(dieteticProfileService.getMyProfile(authenticatedUser)).thenReturn(response);

        mockMvc.perform(get("/api/profile/me"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.targetCalories").value(2100));
    }

    /**
     * Verifies that GET /api/profile/me returns 404 Not Found when the user has no profile.
     */
    @Test
    void shouldReturnNotFound_whenProfileDoesNotExist() throws Exception {
        when(dieteticProfileService.getMyProfile(authenticatedUser))
                .thenThrow(new ResourceNotFoundException("Profile not found for this user"));

        mockMvc.perform(get("/api/profile/me"))
                .andExpect(status().isNotFound());
    }

    /**
     * Verifies that PUT /api/profile returns 200 OK with the updated profile when payload is valid.
     */
    @Test
    void shouldUpdateProfile_whenRequestIsValid() throws Exception {
        DieteticProfileResponse response = createSampleResponse();
        when(dieteticProfileService.update(eq(authenticatedUser), any())).thenReturn(response);

        mockMvc.perform(put("/api/profile")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(validProfileJson()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.heightCm").value(170));
    }

    /**
     * Verifies that PUT /api/profile returns 404 Not Found with ProblemDetail
     * when updating a non-existent profile.
     */
    @Test
    void shouldReturnNotFoundProblemDetail_whenUpdatingMissingProfile() throws Exception {
        when(dieteticProfileService.update(eq(authenticatedUser), any()))
                .thenThrow(new ResourceNotFoundException("Profile not found for this user"));

        mockMvc.perform(put("/api/profile")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(validProfileJson()))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.title").value("Resource Not Found"))
                .andExpect(jsonPath("$.detail").value("Profile not found for this user"));
    }

    private String validProfileJson() {
        return """
                {
                  "gender": "%s",
                  "dieteticGoal": "MAINTAIN",
                  "heightCm": 170,
                  "weightKg": 65.0,
                  "activityLevel": "%s",
                  "trainingQuantity": "%s",
                  "preferredMealTypes": ["BREAKFAST", "LUNCH", "DINNER"]
                }
                """.formatted(
                GenderEnum.values()[0].name(),
                ActivityLevelEnum.values()[0].name(),
                TrainingQuantityEnum.values()[0].name()
        );
    }

    private DieteticProfileResponse createSampleResponse() {
        return new DieteticProfileResponse(
                UUID.randomUUID(),
                GenderEnum.values()[0],
                DieteticGoalEnum.MAINTAIN,
                170,
                65.0,
                ActivityLevelEnum.values()[0],
                TrainingQuantityEnum.values()[0],
                List.of(MealTypeEnum.BREAKFAST, MealTypeEnum.LUNCH, MealTypeEnum.DINNER),
                2100,
                157.5,
                58.3,
                236.2,
                800.0,
                80.0,
                15.0,
                15.0,
                2.4,
                LocalDateTime.now()
        );
    }
}