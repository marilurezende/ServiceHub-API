package com.marialuiza.pbl_service_hub_api.config;

import com.marialuiza.pbl_service_hub_api.model.user.Role;
import com.marialuiza.pbl_service_hub_api.model.v1.Account;
import com.marialuiza.pbl_service_hub_api.repository.v1.AccountRepository;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.CommandLineRunner;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.security.crypto.password.PasswordEncoder;

@Configuration
public class AdminBootstrap {
    @Bean
    CommandLineRunner createInitialAdmin(AccountRepository accounts, PasswordEncoder encoder,
                                         @Value("${APP_ADMIN_EMAIL:}") String email,
                                         @Value("${APP_ADMIN_PASSWORD:}") String password) {
        return args -> {
            if (email.isBlank() || password.length() < 12) {
                throw new IllegalStateException("APP_ADMIN_EMAIL e APP_ADMIN_PASSWORD (mínimo de 12 caracteres) são obrigatórios.");
            }
            String normalizedEmail = email.trim().toLowerCase(java.util.Locale.ROOT);
            if (!accounts.existsByEmailIgnoreCase(normalizedEmail)) {
                accounts.save(new Account("Administrador", normalizedEmail, encoder.encode(password), Role.ADMIN));
            }
        };
    }
}
