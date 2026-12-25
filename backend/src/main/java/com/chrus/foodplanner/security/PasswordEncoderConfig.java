package com.chrus.foodplanner.security;

import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.security.crypto.password.PasswordEncoder;

/**
 * Configuration class responsible for the password encoding mechanism in the application.
 * Passwords are never stored in plain text, only as hashes created by the encoder defined here.
 * The same encoder is used to check the password during login.
 */
@Configuration
public class PasswordEncoderConfig {

    /**
     * Provides the {@link PasswordEncoder} for the rest of the application to use.
     * Utilizes the BCrypt algorithm, which is an industry standard
     * for secure user password hashing.
     *
     * @return a {@link BCryptPasswordEncoder} instance
     */
    @Bean
    public PasswordEncoder passwordEncoder() {
        return new BCryptPasswordEncoder();
    }
}
