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

@Component
@RequiredArgsConstructor
public class DataInitializer implements CommandLineRunner {

    private final UserRepository userRepository;
    private final PasswordEncoder passwordEncoder;
    private final DataSource dataSource;

    @Value("${app.admin.email}")
    private String adminEmail;

    @Value("${app.admin.password}")
    private String adminPassword;

    @Override
    public void run(String @NonNull ... args) {
        if (userRepository.findByEmail(adminEmail).isEmpty()) {
            User admin = new User();
            admin.setEmail(adminEmail);
            admin.setPasswordHash(passwordEncoder.encode(adminPassword));
            admin.setRole(RoleEnum.ADMIN);
            admin.setFirstName("System");
            admin.setLastName("Admin");
            admin.setDateOfBirth(LocalDate.of(1990, 1, 1));

            userRepository.save(admin);
            System.out.println(">> Created default admin: " + adminEmail);
        }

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
}