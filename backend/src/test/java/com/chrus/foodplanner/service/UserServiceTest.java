package com.chrus.foodplanner.service;

import com.chrus.foodplanner.dto.LoginRequest;
import com.chrus.foodplanner.dto.RegisterRequest;
import com.chrus.foodplanner.dto.UserUpdateRequest;
import com.chrus.foodplanner.exception.DuplicateResourceException;
import com.chrus.foodplanner.exception.ResourceNotFoundException;
import com.chrus.foodplanner.model.User;
import com.chrus.foodplanner.model.enums.RoleEnum;
import com.chrus.foodplanner.repository.MealRepository;
import com.chrus.foodplanner.repository.UserRepository;
import com.chrus.foodplanner.security.JwtService;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.InOrder;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.authentication.BadCredentialsException;
import org.springframework.security.crypto.password.PasswordEncoder;

import java.time.LocalDate;
import java.util.Optional;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

/**
 * Unit tests for {@link UserService}, verifying registration, authentication,
 * account updates, and role-based deletion rules.
 */
@ExtendWith(MockitoExtension.class)
class UserServiceTest {

    @Mock
    private UserRepository userRepository;

    @Mock
    private MealRepository mealRepository;

    @Mock
    private PasswordEncoder passwordEncoder;

    @Mock
    private JwtService jwtService;

    @Mock
    private DieteticProfileService dieteticProfileService;

    @InjectMocks
    private UserService userService;

    /**
     * Verifies that registering a new user hashes the password, assigns the default USER role,
     * and persists all provided profile fields.
     */
    @Test
    void shouldRegisterUserWithEncodedPasswordAndUserRole() {
        RegisterRequest request = new RegisterRequest();
        request.setFirstName("Anna");
        request.setLastName("Kowalska");
        request.setEmail("anna@example.com");
        request.setDateOfBirth(LocalDate.of(1998, 5, 12));
        request.setPassword("secret123");

        when(userRepository.existsByEmail("anna@example.com")).thenReturn(false);
        when(passwordEncoder.encode("secret123")).thenReturn("hashed-password");
        when(userRepository.save(any(User.class))).thenAnswer(invocation -> invocation.getArgument(0));

        User saved = userService.register(request);

        ArgumentCaptor<User> userCaptor = ArgumentCaptor.forClass(User.class);
        verify(userRepository).save(userCaptor.capture());

        User captured = userCaptor.getValue();
        assertThat(captured.getEmail()).isEqualTo("anna@example.com");
        assertThat(captured.getFirstName()).isEqualTo("Anna");
        assertThat(captured.getLastName()).isEqualTo("Kowalska");
        assertThat(captured.getDateOfBirth()).isEqualTo(LocalDate.of(1998, 5, 12));
        assertThat(captured.getPasswordHash()).isEqualTo("hashed-password");
        assertThat(captured.getRole()).isEqualTo(RoleEnum.USER);
        assertThat(saved).isSameAs(captured);
    }

    /**
     * Verifies that registration fails with {@link DuplicateResourceException}
     * when the email address is already taken.
     */
    @Test
    void shouldThrowDuplicateResourceException_whenRegisteringWithExistingEmail() {
        RegisterRequest request = new RegisterRequest();
        request.setEmail("taken@example.com");
        when(userRepository.existsByEmail("taken@example.com")).thenReturn(true);

        assertThatThrownBy(() -> userService.register(request))
                .isInstanceOf(DuplicateResourceException.class)
                .hasMessage("Email already in use");

        verify(userRepository, never()).save(any());
    }

    /**
     * Verifies that login returns a signed JWT token when email and password are valid.
     */
    @Test
    void shouldReturnJwtToken_whenCredentialsAreValid() {
        LoginRequest request = new LoginRequest();
        request.setEmail("anna@example.com");
        request.setPassword("secret123");

        User user = createUser(RoleEnum.USER);
        user.setEmail("anna@example.com");
        user.setPasswordHash("hashed-password");

        when(userRepository.findByEmail("anna@example.com")).thenReturn(Optional.of(user));
        when(passwordEncoder.matches("secret123", "hashed-password")).thenReturn(true);
        when(jwtService.generateToken(user)).thenReturn("jwt-token");

        String token = userService.login(request);

        assertThat(token).isEqualTo("jwt-token");
    }

    /**
     * Verifies that login throws {@link BadCredentialsException} when no user matches the given email.
     */
    @Test
    void shouldThrowBadCredentialsException_whenEmailNotFound() {
        LoginRequest request = new LoginRequest();
        request.setEmail("unknown@example.com");
        request.setPassword("secret123");

        when(userRepository.findByEmail("unknown@example.com")).thenReturn(Optional.empty());

        assertThatThrownBy(() -> userService.login(request))
                .isInstanceOf(BadCredentialsException.class)
                .hasMessage("Invalid email or password");

        verifyNoInteractions(jwtService);
    }

    /**
     * Verifies that login throws {@link BadCredentialsException} when the password does not match the stored hash.
     */
    @Test
    void shouldThrowBadCredentialsException_whenPasswordDoesNotMatch() {
        LoginRequest request = new LoginRequest();
        request.setEmail("anna@example.com");
        request.setPassword("wrong-password");

        User user = createUser(RoleEnum.USER);
        user.setPasswordHash("hashed-password");

        when(userRepository.findByEmail("anna@example.com")).thenReturn(Optional.of(user));
        when(passwordEncoder.matches("wrong-password", "hashed-password")).thenReturn(false);

        assertThatThrownBy(() -> userService.login(request))
                .isInstanceOf(BadCredentialsException.class)
                .hasMessage("Invalid email or password");

        verifyNoInteractions(jwtService);
    }

    /**
     * Verifies that updating account details modifies the user entity fields and saves it.
     */
    @Test
    void shouldUpdateUserAccountAndSave() {
        User currentUser = createUser(RoleEnum.USER);
        UserUpdateRequest request = new UserUpdateRequest();
        request.setFirstName("NoweImie");
        request.setLastName("NoweNazwisko");
        request.setDateOfBirth(LocalDate.of(2000, 1, 15));

        userService.updateAccount(currentUser, request);

        assertThat(currentUser.getFirstName()).isEqualTo("NoweImie");
        assertThat(currentUser.getLastName()).isEqualTo("NoweNazwisko");
        assertThat(currentUser.getDateOfBirth()).isEqualTo(LocalDate.of(2000, 1, 15));
        verify(userRepository).save(currentUser);
    }

    /**
     * Verifies that a regular user can delete their own account
     * and that meals used by others are handed over to the administrator first.
     */
    @Test
    void shouldDeleteCurrentUser_whenRoleIsUser() {
        User currentUser = createUser(RoleEnum.USER);
        User admin = createUser(RoleEnum.ADMIN);
        when(userRepository.findFirstByRoleOrderByCreatedAtAsc(RoleEnum.ADMIN)).thenReturn(Optional.of(admin));

        userService.deleteCurrentUser(currentUser);

        InOrder inOrder = inOrder(mealRepository, userRepository);
        inOrder.verify(mealRepository).transferMealsUsedByOthers(currentUser, admin);
        inOrder.verify(userRepository).delete(currentUser);
    }

    /**
     * Verifies that an administrator cannot delete their own account.
     */
    @Test
    void shouldThrowIllegalStateException_whenAdminTriesToDeleteOwnAccount() {
        User admin = createUser(RoleEnum.ADMIN);

        assertThatThrownBy(() -> userService.deleteCurrentUser(admin))
                .isInstanceOf(IllegalStateException.class)
                .hasMessage("System administrator account cannot be deleted.");

        verify(userRepository, never()).delete(any());
    }

    /**
     * Verifies that an administrator can delete an existing regular user by ID
     * and takes over the meals used by others before the account is removed.
     */
    @Test
    void shouldDeleteTargetUser_whenRequestedByAdmin() {
        User admin = createUser(RoleEnum.ADMIN);
        User targetUser = createUser(RoleEnum.USER);

        when(userRepository.findById(targetUser.getId())).thenReturn(Optional.of(targetUser));

        userService.deleteUserByAdmin(admin, targetUser.getId());

        InOrder inOrder = inOrder(mealRepository, userRepository);
        inOrder.verify(mealRepository).transferMealsUsedByOthers(targetUser, admin);
        inOrder.verify(userRepository).delete(targetUser);
    }

    /**
     * Verifies that a non-administrator receives {@link AccessDeniedException}
     * when attempting to delete another user.
     */
    @Test
    void shouldThrowAccessDeniedException_whenNonAdminTriesToDeleteUser() {
        User regularUser = createUser(RoleEnum.USER);
        UUID targetId = UUID.randomUUID();

        assertThatThrownBy(() -> userService.deleteUserByAdmin(regularUser, targetId))
                .isInstanceOf(AccessDeniedException.class)
                .hasMessage("Only administrators can delete other users.");

        verifyNoInteractions(userRepository);
    }

    /**
     * Verifies that deleting a non-existent user ID throws {@link ResourceNotFoundException}.
     */
    @Test
    void shouldThrowResourceNotFoundException_whenTargetUserDoesNotExist() {
        User admin = createUser(RoleEnum.ADMIN);
        UUID missingId = UUID.randomUUID();

        when(userRepository.findById(missingId)).thenReturn(Optional.empty());

        assertThatThrownBy(() -> userService.deleteUserByAdmin(admin, missingId))
                .isInstanceOf(ResourceNotFoundException.class)
                .hasMessage("User not found.");

        verify(userRepository, never()).delete(any());
    }

    /**
     * Verifies that an administrator cannot delete another administrator account.
     */
    @Test
    void shouldThrowIllegalStateException_whenAdminTriesToDeleteAnotherAdmin() {
        User admin = createUser(RoleEnum.ADMIN);
        User anotherAdmin = createUser(RoleEnum.ADMIN);

        when(userRepository.findById(anotherAdmin.getId())).thenReturn(Optional.of(anotherAdmin));

        assertThatThrownBy(() -> userService.deleteUserByAdmin(admin, anotherAdmin.getId()))
                .isInstanceOf(IllegalStateException.class)
                .hasMessage("System administrator account cannot be deleted.");

        verify(userRepository, never()).delete(any());
    }

    private User createUser(RoleEnum role) {
        User user = new User();
        user.setId(UUID.randomUUID());
        user.setRole(role);
        return user;
    }
}