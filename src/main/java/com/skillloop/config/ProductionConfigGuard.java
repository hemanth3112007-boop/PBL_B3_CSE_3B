package com.skillloop.config;

import jakarta.annotation.PostConstruct;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Profile;
import org.springframework.stereotype.Component;

@Component
@Profile("postgres")
public class ProductionConfigGuard {

    private final String jwtSecret;

    public ProductionConfigGuard(@Value("${skillloop.jwt.secret:}") String jwtSecret) {
        this.jwtSecret = jwtSecret;
    }

    @PostConstruct
    public void validateProductionSecrets() {
        if (jwtSecret == null || jwtSecret.isBlank() || jwtSecret.trim().length() < 32) {
            throw new IllegalStateException(
                    "SKILLLOOP_JWT_SECRET must be explicitly set to a strong secret (>= 32 characters) in the 'postgres' profile.");
        }
    }
}