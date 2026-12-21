package com.company.autoplatform.config;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.boot.autoconfigure.AutoConfigurations;
import org.springframework.boot.autoconfigure.context.PropertyPlaceholderAutoConfiguration;
import org.springframework.boot.test.context.ConfigDataApplicationContextInitializer;
import org.springframework.boot.test.context.runner.ApplicationContextRunner;
import org.springframework.core.env.MapPropertySource;
import org.springframework.core.env.StandardEnvironment;

import java.util.Arrays;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;

class ProductionSecurityConfigTests {

    private static final String[] PRODUCTION_VALUES = {
            "AUTO_PLATFORM_CRYPTO_SECRET=production-crypto-test-value",
            "AUTO_PLATFORM_SUPER_ADMIN_PASSWORD=production-admin-test-password",
            "APP_SECURITY_ALLOWED_ORIGIN_PATTERNS=https://platform.example.com"
    };

    @Test
    void acceptsExplicitProductionValuesAndAiFallback() {
        productionRunner().run(context -> {
            assertThat(context).hasNotFailed().hasSingleBean(ProductionSecurityConfig.class);
            assertThat(context.getEnvironment().getProperty("app.ai.secret"))
                    .isEqualTo("production-crypto-test-value");
            assertThat(context.getEnvironment().getProperty("app.security.allowed-origin-patterns"))
                    .isEqualTo("https://platform.example.com");
            assertThat(context.getEnvironment().getProperty("server.forward-headers-strategy"))
                    .isEqualTo("framework");
            assertThat(context.getEnvironment().getProperty("autoplatform.mock.execution-secret"))
                    .isEqualTo("production-crypto-test-value");
            assertThat(context.getEnvironment().getProperty("autoplatform.mock.require-execution-token"))
                    .isEqualTo("true");
        });
    }

    @Test
    void acceptsSeparateAiSecretWithoutTrimmingIt() {
        productionRunner().withInitializer(context -> context.getEnvironment().getPropertySources()
                        .addFirst(new MapPropertySource("explicit-ai-secret",
                                Map.of("AUTO_PLATFORM_AI_SECRET", " separate-ai-test-value "))))
                .run(context -> {
                    assertThat(context).hasNotFailed();
                    assertThat(context.getEnvironment().getProperty("app.ai.secret"))
                            .isEqualTo(" separate-ai-test-value ");
                });
    }

    @ParameterizedTest
    @ValueSource(strings = {"AUTO_PLATFORM_CRYPTO_SECRET", "AUTO_PLATFORM_SUPER_ADMIN_PASSWORD",
            "APP_SECURITY_ALLOWED_ORIGIN_PATTERNS"})
    void refusesMissingProductionConfiguration(String missingProperty) {
        runner().withPropertyValues("spring.profiles.active=production")
                .withPropertyValues(Arrays.stream(PRODUCTION_VALUES)
                        .filter(property -> !property.startsWith(missingProperty + "="))
                        .toArray(String[]::new))
                .run(context -> assertThat(context).hasFailed());
    }

    @Test
    void acceptsSeparateMockSecretWithoutTrimmingIt() {
        productionRunner().withInitializer(context -> context.getEnvironment().getPropertySources()
                        .addFirst(new MapPropertySource("explicit-mock-secret",
                                Map.of("AUTO_PLATFORM_MOCK_EXECUTION_SECRET", " separate-mock-test-value "))))
                .run(context -> {
                    assertThat(context).hasNotFailed();
                    assertThat(context.getEnvironment().getProperty("autoplatform.mock.execution-secret"))
                            .isEqualTo(" separate-mock-test-value ");
                });
    }

    @ParameterizedTest
    @ValueSource(strings = {"app.crypto.secret", "app.ai.secret", "app.super-admin.password",
            "autoplatform.mock.execution-secret",
            "app.security.allowed-origin-patterns"})
    void refusesBlankProductionValues(String property) {
        productionRunner().withPropertyValues(property + "=")
                .run(context -> assertThat(context.getStartupFailure())
                        .hasRootCauseMessage(property + " must not be blank in production"));
    }

    @ParameterizedTest
    @CsvSource({"app.crypto.secret,auto-platform-ai-secret", "app.ai.secret,auto-platform-ai-secret",
            "app.super-admin.password,superadmin123",
            "autoplatform.mock.execution-secret,change-me-in-production"})
    void refusesKnownDevelopmentDefaults(String property, String value) {
        productionRunner().withPropertyValues(property + "=" + value)
                .run(context -> assertThat(context.getStartupFailure())
                        .hasRootCauseMessage(property + " must not use the development default in production"));
    }

    @Test
    void validationOnlyAppliesToProductionProfile() {
        runner().run(context -> {
            assertThat(context).hasNotFailed().doesNotHaveBean(ProductionSecurityConfig.class);
            assertThat(context.getEnvironment().getProperty("app.crypto.secret")).isEqualTo("auto-platform-ai-secret");
        });
    }

    private ApplicationContextRunner productionRunner() {
        return runner().withPropertyValues("spring.profiles.active=production")
                .withPropertyValues(PRODUCTION_VALUES);
    }

    private ApplicationContextRunner runner() {
        return new ApplicationContextRunner()
                .withInitializer(context -> {
                    // Keep host environment secrets out of configuration failure tests.
                    context.getEnvironment().getPropertySources().remove(StandardEnvironment.SYSTEM_ENVIRONMENT_PROPERTY_SOURCE_NAME);
                    context.getEnvironment().getPropertySources().remove(StandardEnvironment.SYSTEM_PROPERTIES_PROPERTY_SOURCE_NAME);
                })
                .withInitializer(new ConfigDataApplicationContextInitializer())
                .withPropertyValues("spring.config.location=classpath:/application.properties")
                .withConfiguration(AutoConfigurations.of(PropertyPlaceholderAutoConfiguration.class))
                .withUserConfiguration(ProductionSecurityConfig.class);
    }
}
