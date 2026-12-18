package com.company.autoplatform.webuiautomation;

import org.junit.jupiter.api.Test;

import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;

import static org.assertj.core.api.Assertions.assertThat;

class LocalRunnerCollectValidationTokenServiceTests {

    @Test
    void tokenIsBoundToTaskAndRunnerAndExpires() {
        Instant issuedAt = Instant.parse("2026-12-18T10:00:00Z");
        Clock clock = Clock.fixed(issuedAt, ZoneOffset.UTC);
        LocalRunnerCollectValidationTokenService service = new LocalRunnerCollectValidationTokenService(
                "test-signing-secret", 3600, clock);

        String token = service.issue(42L, "local-runner");

        assertThat(service.isValid(token, 42L, "local-runner")).isTrue();
        assertThat(service.isValid(token, 43L, "local-runner")).isFalse();
        assertThat(service.isValid(token, 42L, "another-runner")).isFalse();
        assertThat(service.isValid(token + "x", 42L, "local-runner")).isFalse();

        LocalRunnerCollectValidationTokenService expiredService = new LocalRunnerCollectValidationTokenService(
                "test-signing-secret", 3600, Clock.fixed(issuedAt.plusSeconds(3601), ZoneOffset.UTC));
        assertThat(expiredService.isValid(token, 42L, "local-runner")).isFalse();
        LocalRunnerCollectValidationTokenService futureTokenService = new LocalRunnerCollectValidationTokenService(
                "test-signing-secret", 3600, Clock.fixed(issuedAt.minusSeconds(61), ZoneOffset.UTC));
        assertThat(futureTokenService.isValid(token, 42L, "local-runner")).isFalse();
        assertThat(service.isValid(null, 42L, "local-runner")).isFalse();
        assertThat(service.isValid("malformed", 42L, "local-runner")).isFalse();
    }
}
