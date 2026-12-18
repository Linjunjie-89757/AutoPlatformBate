package com.company.autoplatform.config;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Configuration;
import org.springframework.context.annotation.Profile;

@Configuration(proxyBeanMethods = false)
@Profile("production")
public class ProductionSecurityConfig {

    public ProductionSecurityConfig(
            @Value("${app.crypto.secret}") String cryptoSecret,
            @Value("${app.ai.secret}") String aiSecret,
            @Value("${app.super-admin.password}") String adminPassword,
            @Value("${autoplatform.mock.execution-secret}") String mockExecutionSecret,
            @Value("${app.security.allowed-origin-patterns}") String allowedOrigins
    ) {
        requireProductionValue("app.crypto.secret", cryptoSecret, "auto-platform-ai-secret");
        requireProductionValue("app.ai.secret", aiSecret, "auto-platform-ai-secret");
        requireProductionValue("app.super-admin.password", adminPassword, "superadmin123");
        requireProductionValue("autoplatform.mock.execution-secret", mockExecutionSecret, "change-me-in-production");
        requireProductionValue("app.security.allowed-origin-patterns", allowedOrigins, null);
    }

    private static void requireProductionValue(String property, String value, String developmentDefault) {
        if (value == null || value.isBlank()) {
            throw new IllegalStateException(property + " must not be blank in production");
        }
        if (value.strip().equals(developmentDefault)) {
            throw new IllegalStateException(property + " must not use the development default in production");
        }
    }
}
