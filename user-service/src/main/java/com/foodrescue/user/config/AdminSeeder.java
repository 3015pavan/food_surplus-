package com.foodrescue.user.config;

import com.foodrescue.user.model.Role;
import com.foodrescue.user.model.User;
import com.foodrescue.user.repository.UserRepository;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.CommandLineRunner;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.security.crypto.password.PasswordEncoder;

@Configuration
public class AdminSeeder {

    @Bean
    CommandLineRunner seedAdmin(
            UserRepository repository,
            PasswordEncoder passwordEncoder,
            @Value("${app.admin.email}") String email,
            @Value("${app.admin.password}") String password) {
        return args -> {
            if (!repository.existsByEmailIgnoreCase(email)) {
                repository.save(new User(
                        "Food Rescue Admin",
                        email.trim().toLowerCase(),
                        passwordEncoder.encode(password),
                        Role.ADMIN,
                        "System",
                        null,
                        null));
            }
        };
    }
}
