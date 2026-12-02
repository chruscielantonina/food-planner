package com.chrus.foodplanner.controller;

import com.chrus.foodplanner.exception.GlobalExceptionHandler;
import com.chrus.foodplanner.exception.ResourceNotFoundException;
import com.chrus.foodplanner.model.User;
import com.chrus.foodplanner.model.enums.RoleEnum;
import com.chrus.foodplanner.service.UserService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.core.MethodParameter;
import org.springframework.http.MediaType;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import org.springframework.web.bind.support.WebDataBinderFactory;
import org.springframework.web.context.request.NativeWebRequest;
import org.springframework.web.method.support.HandlerMethodArgumentResolver;
import org.springframework.web.method.support.ModelAndViewContainer;

import java.time.LocalDate;
import java.util.UUID;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

/**
 * Web layer tests for {@link UserController}, verifying HTTP routing, request validation,
 * and RFC 9457 {@code ProblemDetail} error responses produced by {@link GlobalExceptionHandler}.
 */
@ExtendWith(MockitoExtension.class)
class UserControllerTest {

    @Mock
    private UserService userService;

    private MockMvc mockMvc;
    private User authenticatedUser;

    @BeforeEach
    void setUp() {
        authenticatedUser = new User();
        authenticatedUser.setId(UUID.randomUUID());
        authenticatedUser.setEmail("anna@example.com");
        authenticatedUser.setFirstName("Anna");
        authenticatedUser.setLastName("Kowalska");
        authenticatedUser.setDateOfBirth(LocalDate.of(1998, 5, 12));
        authenticatedUser.setRole(RoleEnum.USER);

        mockMvc = MockMvcBuilders.standaloneSetup(new UserController(userService))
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
     * Verifies that GET /api/users/me returns 200 OK with the authenticated user's profile fields.
     */
    @Test
    void shouldReturnCurrentUserProfile() throws Exception {
        mockMvc.perform(get("/api/users/me"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.id").value(authenticatedUser.getId().toString()))
                .andExpect(jsonPath("$.email").value("anna@example.com"))
                .andExpect(jsonPath("$.firstName").value("Anna"))
                .andExpect(jsonPath("$.lastName").value("Kowalska"));
    }

    /**
     * Verifies that PUT /api/users/me returns 200 OK when the request body is valid.
     */
    @Test
    void shouldUpdateCurrentUser_whenRequestIsValid() throws Exception {
        String validJson = """
                {
                  "firstName": "NoweImie",
                  "lastName": "NoweNazwisko",
                  "dateOfBirth": "2000-01-15"
                }
                """;

        mockMvc.perform(put("/api/users/me")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(validJson))
                .andExpect(status().isOk())
                .andExpect(content().string("Account updated successfully."));

        verify(userService).updateAccount(eq(authenticatedUser), any());
    }

    /**
     * Verifies that PUT /api/users/me returns 400 Bad Request when required fields are missing.
     */
    @Test
    void shouldReturnBadRequest_whenUpdateRequestIsInvalid() throws Exception {
        mockMvc.perform(put("/api/users/me")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{}"))
                .andExpect(status().isBadRequest());

        verifyNoInteractions(userService);
    }

    /**
     * Verifies that DELETE /api/users/me returns 204 No Content on successful deletion.
     */
    @Test
    void shouldDeleteCurrentUser() throws Exception {
        mockMvc.perform(delete("/api/users/me"))
                .andExpect(status().isNoContent());

        verify(userService).deleteCurrentUser(authenticatedUser);
    }

    /**
     * Verifies that DELETE /api/users/me returns 400 Bad Request with ProblemDetail
     * when the service rejects administrator self-deletion.
     */
    @Test
    void shouldReturnBadRequestProblemDetail_whenAdminDeletesOwnAccount() throws Exception {
        doThrow(new IllegalStateException("System administrator account cannot be deleted."))
                .when(userService).deleteCurrentUser(authenticatedUser);

        mockMvc.perform(delete("/api/users/me"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.title").value("Bad Request"))
                .andExpect(jsonPath("$.detail").value("System administrator account cannot be deleted."));
    }

    /**
     * Verifies that DELETE /api/users/{id} returns 403 Forbidden with ProblemDetail
     * when a non-administrator attempts to delete another user.
     */
    @Test
    void shouldReturnForbiddenProblemDetail_whenNonAdminDeletesUser() throws Exception {
        UUID targetId = UUID.randomUUID();
        doThrow(new AccessDeniedException("Only administrators can delete other users."))
                .when(userService).deleteUserByAdmin(authenticatedUser, targetId);

        mockMvc.perform(delete("/api/users/{id}", targetId))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.title").value("Forbidden"))
                .andExpect(jsonPath("$.detail").value("Only administrators can delete other users."));
    }

    /**
     * Verifies that DELETE /api/users/{id} returns 404 Not Found with ProblemDetail
     * when the target user does not exist.
     */
    @Test
    void shouldReturnNotFoundProblemDetail_whenTargetUserDoesNotExist() throws Exception {
        UUID missingId = UUID.randomUUID();
        doThrow(new ResourceNotFoundException("User not found."))
                .when(userService).deleteUserByAdmin(authenticatedUser, missingId);

        mockMvc.perform(delete("/api/users/{id}", missingId))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.title").value("Resource Not Found"))
                .andExpect(jsonPath("$.detail").value("User not found."));
    }
}