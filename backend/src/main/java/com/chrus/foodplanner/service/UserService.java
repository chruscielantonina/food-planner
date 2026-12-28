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
import lombok.RequiredArgsConstructor;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.authentication.BadCredentialsException;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import com.chrus.foodplanner.dto.UserResponse;
import java.util.Comparator;
import java.util.List;

import java.util.UUID;

/**
 * Service responsible for user accounts, including registration, login, editing account data
 * and account deletion. It also lets administrators browse and delete the accounts of other users.
 * Administrator accounts are protected and cannot be deleted.
 */
@Service
@RequiredArgsConstructor
public class UserService {

    /** Provides access to user accounts. */
    private final UserRepository userRepository;

    /** Used to hand over meals needed by other users before an account is deleted. */
    private final MealRepository mealRepository;

    /** Hashes passwords and verifies them during login. */
    private final PasswordEncoder passwordEncoder;

    /** Generates the token returned after a successful login. */
    private final JwtService jwtService;

    /** Recalculates nutritional targets when the user's age changes. */
    private final DieteticProfileService dieteticProfileService;

    /**
     * Registers a new user in the system after validating the email uniqueness
     * and hashing the password.
     *
     * @param request the registration data transfer object containing user details
     * @return the saved {@link User} entity
     * @throws DuplicateResourceException if the email is already in use
     */
    @Transactional
    public User register(RegisterRequest request) {
        if (userRepository.existsByEmail(request.getEmail())) {
            throw new DuplicateResourceException("Email already in use");
        }
        User user = new User();
        user.setFirstName(request.getFirstName());
        user.setLastName(request.getLastName());
        user.setEmail(request.getEmail());
        user.setDateOfBirth(request.getDateOfBirth());
        user.setPasswordHash(passwordEncoder.encode(request.getPassword()));
        user.setRole(RoleEnum.USER);
        return userRepository.save(user);
    }

    /**
     * Authenticates a user based on their email and password,
     * and generates a JWT token upon successful verification.
     *
     * @param request the login request containing email and password
     * @return a signed JWT token string
     * @throws BadCredentialsException if the email is not found or password does not match
     */
    @Transactional(readOnly = true)
    public String login(LoginRequest request) {
        User user = userRepository.findByEmail(request.getEmail())
                .orElseThrow(() -> new BadCredentialsException("Invalid email or password"));

        if (!passwordEncoder.matches(request.getPassword(), user.getPasswordHash())) {
            throw new BadCredentialsException("Invalid email or password");
        }

        return jwtService.generateToken(user);
    }

    /**
     * Updates the currently authenticated user's profile information.
     * All fields are required and validated by the controller.
     * A new date of birth changes the user's age, so the nutritional targets are recalculated.
     *
     * @param currentUser the currently authenticated user
     * @param request     the data transfer object containing fields to update
     */
    @Transactional
    public void updateAccount(User currentUser, UserUpdateRequest request) {
        boolean dateOfBirthChanged = !request.getDateOfBirth().equals(currentUser.getDateOfBirth());

        currentUser.setFirstName(request.getFirstName());
        currentUser.setLastName(request.getLastName());
        currentUser.setDateOfBirth(request.getDateOfBirth());

        userRepository.save(currentUser);

        if (dateOfBirthChanged) {
            dieteticProfileService.recalculateTargets(currentUser);
        }
    }

    /**
     * Deletes the currently authenticated user from the database.
     * Meals that other users have planned are handed over to the administrator.
     *
     * @param currentUser the user entity to be deleted
     * @throws IllegalStateException if the user is an administrator or no administrator account exists
     */
    @Transactional
    public void deleteCurrentUser(User currentUser) {
        if (currentUser.getRole() == RoleEnum.ADMIN) {
            throw new IllegalStateException("System administrator account cannot be deleted.");
        }
        User admin = userRepository.findFirstByRoleOrderByCreatedAtAsc(RoleEnum.ADMIN)
                .orElseThrow(() -> new IllegalStateException("Administrator account not found."));

        deleteAccount(currentUser, admin);
    }

    /**
     * Deletes a user by their ID. Only administrators can perform this action.
     * Protects administrator accounts from being deleted.
     * Meals that other users have planned are handed over to the administrator.
     *
     * @param currentUser the currently authenticated user performing the action
     * @param userId      the UUID of the user to be deleted
     * @throws AccessDeniedException     if the current user is not an administrator
     * @throws ResourceNotFoundException if the target user does not exist
     * @throws IllegalStateException     if the target user is an administrator
     */
    @Transactional
    public void deleteUserByAdmin(User currentUser, UUID userId) {
        if (currentUser.getRole() != RoleEnum.ADMIN) {
            throw new AccessDeniedException("Only administrators can delete other users.");
        }

        User userToDelete = userRepository.findById(userId)
                .orElseThrow(() -> new ResourceNotFoundException("User not found."));

        if (userToDelete.getRole() == RoleEnum.ADMIN) {
            throw new IllegalStateException("System administrator account cannot be deleted.");
        }

        deleteAccount(userToDelete, currentUser);
    }

    /**
     * Deletes the account together with its data. Meals used in other users' schedules
     * or batch cooking stay in the database and get a new owner.
     *
     * @param user         the user whose account is deleted
     * @param newMealOwner the administrator who takes over the meals used by others
     */
    private void deleteAccount(User user, User newMealOwner) {
        mealRepository.transferMealsUsedByOthers(user, newMealOwner);
        userRepository.delete(user);
    }

    /**
     * Retrieves all user accounts sorted by email address. Only administrators can perform this action.
     *
     * @param currentUser the currently authenticated user
     * @return a list of {@link UserResponse} DTOs
     * @throws AccessDeniedException if the current user is not an administrator
     */
    @Transactional(readOnly = true)
    public List<UserResponse> getAllUsers(User currentUser) {
        if (currentUser.getRole() != RoleEnum.ADMIN) {
            throw new AccessDeniedException("Only administrators can view all users.");
        }

        return userRepository.findAll().stream()
                .sorted(Comparator.comparing(User::getEmail, String.CASE_INSENSITIVE_ORDER))
                .map(user -> new UserResponse(
                        user.getId(),
                        user.getEmail(),
                        user.getFirstName(),
                        user.getLastName(),
                        user.getDateOfBirth(),
                        user.getRole()
                ))
                .toList();
    }
}