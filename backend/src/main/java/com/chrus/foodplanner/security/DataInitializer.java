package com.chrus.foodplanner.security;

import com.chrus.foodplanner.model.User;
import com.chrus.foodplanner.model.enums.RoleEnum;
import com.chrus.foodplanner.repository.IngredientRepository;
import com.chrus.foodplanner.repository.MealRepository;
import com.chrus.foodplanner.repository.TagRepository;
import com.chrus.foodplanner.repository.UserRepository;
import lombok.RequiredArgsConstructor;
import org.jspecify.annotations.NonNull;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.CommandLineRunner;
import org.springframework.core.io.ClassPathResource;
import org.springframework.jdbc.datasource.init.ResourceDatabasePopulator;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Component;
import org.springframework.transaction.support.TransactionTemplate;

import javax.sql.DataSource;
import java.time.LocalDate;
import java.util.Optional;

/**
 * Prepares the database every time the application starts.
 * It makes sure that the admin account matches the configuration and then runs the SQL scripts
 * that add the initial ingredients, tags and meals. Each script runs only when its table is empty,
 * so restarting the application does not bring back data that was renamed or deleted.
 */
@Component
@RequiredArgsConstructor
public class DataInitializer implements CommandLineRunner {

    /** Used to find and save the admin account. */
    private final UserRepository userRepository;

    /** Used to check whether the initial ingredients have already been added. */
    private final IngredientRepository ingredientRepository;

    /** Used to check whether the initial tags have already been added. */
    private final TagRepository tagRepository;

    /** Used to check whether the initial meals have already been added. */
    private final MealRepository mealRepository;

    /** Hashes the admin password and compares it with the stored hash. */
    private final PasswordEncoder passwordEncoder;

    /** Database connection on which the SQL scripts are executed. */
    private final DataSource dataSource;

    /** Runs each script as a whole, so a failed script does not leave partial data behind. */
    private final TransactionTemplate transactionTemplate;

    /** Email address of the default admin account. */
    @Value("${app.admin.email}")
    private String adminEmail;

    /** Plain text password of the default admin account; if blank, the account is not created or updated. */
    @Value("${app.admin.password}")
    private String adminPassword;

    /**
     * Updates the admin account and executes the scripts with initial data.
     * The order matters, because meals refer to the admin account, ingredients and tags.
     *
     * @param args the command line arguments (not used)
     */
    @Override
    public void run(String @NonNull ... args) {
        ensureAdminAccount();

        runScriptIfTableEmpty("init-ingredients.sql", ingredientRepository.count());
        runScriptIfTableEmpty("init-tags.sql", tagRepository.count());
        runScriptIfTableEmpty("init-meals.sql", mealRepository.count());
    }

    /**
     * Executes a script with initial data, unless its table already contains any rows.
     * A script that is missing from the resources is skipped.
     *
     * @param scriptName   the name of the script in the resources
     * @param existingRows the number of rows already stored in the table filled by the script
     */
    private void runScriptIfTableEmpty(String scriptName, long existingRows) {
        ClassPathResource script = new ClassPathResource(scriptName);
        if (existingRows > 0 || !script.exists()) {
            return;
        }

        ResourceDatabasePopulator populator = new ResourceDatabasePopulator(script);
        populator.setSqlScriptEncoding("UTF-8");
        transactionTemplate.executeWithoutResult(status -> populator.execute(dataSource));
        System.out.println(">> Executed " + scriptName);
    }

    /**
     * Creates the default admin account, or brings an existing one in line with the configuration.
     * ADMIN_EMAIL and ADMIN_PASSWORD from the environment are the source of truth: when the password
     * was changed after the database had been created, the stored hash is replaced on the next startup,
     * so the admin can always log in with the currently configured credentials.
     */
    private void ensureAdminAccount() {
        if (adminPassword == null || adminPassword.isBlank()) {
            System.out.println(">> ADMIN_PASSWORD is not set, default admin account was not created or updated");
            return;
        }

        Optional<User> existing = userRepository.findByEmail(adminEmail);

        if (existing.isEmpty()) {
            User admin = new User();
            admin.setEmail(adminEmail);
            admin.setPasswordHash(passwordEncoder.encode(adminPassword));
            admin.setRole(RoleEnum.ADMIN);
            admin.setFirstName("System");
            admin.setLastName("Admin");
            admin.setDateOfBirth(LocalDate.of(1990, 1, 1));

            userRepository.save(admin);
            System.out.println(">> Created default admin: " + adminEmail);
            return;
        }

        User admin = existing.get();
        boolean changed = false;

        if (!passwordEncoder.matches(adminPassword, admin.getPasswordHash())) {
            admin.setPasswordHash(passwordEncoder.encode(adminPassword));
            changed = true;
        }

        if (admin.getRole() != RoleEnum.ADMIN) {
            admin.setRole(RoleEnum.ADMIN);
            changed = true;
        }

        if (changed) {
            userRepository.save(admin);
            System.out.println(">> Updated default admin to match configuration: " + adminEmail);
        }
    }
}
