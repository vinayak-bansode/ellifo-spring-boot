package com.ellifo.backend.config;

import com.ellifo.backend.entity.User;
import com.ellifo.backend.repository.UserRepository;
import java.nio.charset.StandardCharsets;
import java.util.Locale;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.ApplicationRunner;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.security.crypto.password.PasswordEncoder;

@Configuration
public class BootstrapConfig {
    @Bean
    @ConditionalOnProperty(name = "app.bootstrap.enabled", havingValue = "true", matchIfMissing = true)
    ApplicationRunner bootstrapUser(
            UserRepository repository,
            PasswordEncoder encoder,
            @Value("${app.bootstrap.email}") String email,
            @Value("${app.bootstrap.password}") String password,
            @Value("${app.bootstrap.enabled:true}") boolean enabled) {
        return args -> {
            if (!enabled) return;
            if (email.isBlank() && password.isBlank()) return;
            if (email.isBlank()
                    || password.length() < 12
                    || password.getBytes(StandardCharsets.UTF_8).length > 72) {
                throw new IllegalArgumentException(
                        "Set BOOTSTRAP_EMAIL and a password of 12+ characters (max 72 UTF-8 bytes)");
            }

            String normalized = email.trim().toLowerCase(Locale.ROOT);
            if (!repository.findAllByEmailIgnoreCase(normalized).isEmpty()) return;

            User user = new User();
            user.setFirstName("Initial");
            user.setLastName("Admin");
            user.setEmail(normalized);
            user.setPassword(encoder.encode(password));
            user.setVerified(true);
            repository.save(user);
        };
    }
}
