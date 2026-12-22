package com.stockapp.auth.adapter.out.persistence;

import com.stockapp.auth.application.port.out.PasswordHasherPort;
import com.stockapp.auth.application.port.out.UserRepositoryPort;
import com.stockapp.auth.domain.model.Role;
import com.stockapp.auth.domain.model.User;
import org.springframework.boot.ApplicationRunner;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

import java.time.Instant;
import java.util.Set;
import java.util.UUID;

@Configuration
public class DataInitializer {

    @Bean
    public ApplicationRunner seedUsers(UserRepositoryPort userRepository, PasswordHasherPort passwordHasher) {
        return args -> {
            if (!userRepository.existsByEmail("demo@stockapp.io")) {
                userRepository.save(new User(
                        UUID.fromString("11111111-1111-1111-1111-111111111111"),
                        "demo@stockapp.io",
                        "Demo Investor",
                        passwordHasher.hash("Demo@1234"),
                        passwordHasher.hash("123456"),
                        Set.of(Role.ROLE_INVESTOR),
                        Instant.now()
                ));
            }
            if (!userRepository.existsByEmail("admin@stockapp.io")) {
                userRepository.save(new User(
                        UUID.fromString("22222222-2222-2222-2222-222222222222"),
                        "admin@stockapp.io",
                        "Market Admin",
                        passwordHasher.hash("Admin@1234"),
                        passwordHasher.hash("654321"),
                        Set.of(Role.ROLE_ADMIN, Role.ROLE_INVESTOR),
                        Instant.now()
                ));
            }
        };
    }
}
