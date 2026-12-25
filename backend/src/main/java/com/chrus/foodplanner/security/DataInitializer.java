package com.chrus.foodplanner.security;

import com.chrus.foodplanner.model.User;
import com.chrus.foodplanner.model.enums.RoleEnum;
import com.chrus.foodplanner.repository.UserRepository;
import lombok.RequiredArgsConstructor;
import org.jspecify.annotations.NonNull;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.CommandLineRunner;
import org.springframework.core.io.ClassPathResource;
import org.springframework.jdbc.datasource.init.ResourceDatabasePopulator;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Component;

import javax.sql.DataSource;
import java.time.LocalDate;
import java.util.List;
import java.util.Optional;

/**
 * Prepares the database every time the application starts.
 * It makes sure that the admin account matches the configuration and then runs the SQL scripts
 * that add the initial ingredients, tags and meals. The scripts skip rows that already exist,
 * so restarting the application does not create duplicates.
 */
@Component
@RequiredArgsConstructor
public class DataInitializer implements CommandLineRunner {

    /** Used to find and save the admin account. */
    private final UserRepository userRepository;

    /** Hashes the admin password and compares it with the stored hash. */
    private final PasswordEncoder passwordEncoder;

    /** Database connection on which the SQL scripts are executed. */
    private final DataSource dataSource;

    /** Email address of the default admin account. */
    @Value("${app.admin.email}")
    private String adminEmail;

    /** Plain text password of the default admin account; if blank, the account is not created or updated. */
    @Value("${app.admin.password}")
    private String adminPassword;

    /**
     * Updates the admin account and executes the scripts with initial data.
     * The order matters, because meals refer to the admin account, ingredients and tags.
     * Scripts that are missing from the resources are skipped.
     *
     * @param args the command line arguments (not used)
     */
    @Override
    public void run(String @NonNull ... args) {
        ensureAdminAccount();

        List<String> scripts = List.of(
                "init-ingredients.sql",
                "init-tags.sql",
                "init-meals.sql"
        );

        for (String scriptName : scripts) {
            ClassPathResource script = new ClassPathResource(scriptName);
            if (script.exists()) {
                ResourceDatabasePopulator populator = new ResourceDatabasePopulator(script);
                populator.setSqlScriptEncoding("UTF-8");
                populator.execute(dataSource);
                System.out.println(">> Executed " + scriptName);
            }
        }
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
