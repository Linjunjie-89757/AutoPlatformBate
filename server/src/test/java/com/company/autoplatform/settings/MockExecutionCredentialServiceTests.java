package com.company.autoplatform.settings;

import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class MockExecutionCredentialServiceTests {

    @Test
    void refusesBlankSecretsAndPreservesValidSecretBytes() {
        for (String secret : new String[]{null, "", " ", "\t\n"}) {
            assertThatThrownBy(() -> new MockExecutionCredentialService(secret, 3600))
                    .isInstanceOf(IllegalArgumentException.class)
                    .hasMessage("Mock execution secret must not be blank");
        }
        MockExecutionCredentialService service = new MockExecutionCredentialService(" secret ", 3600);
        String token = service.issue("workspace", "mock-app", 42L);
        assertThat(new MockExecutionCredentialService(" secret ", 3600)
                .validate(token, "workspace", "mock-app")).isPresent();
        assertThat(new MockExecutionCredentialService("secret", 3600)
                .validate(token, "workspace", "mock-app")).isEmpty();
    }

    @Test
    void credentialIsBoundToWorkspaceAndApplicationAndSupportsDrafts() {
        MockExecutionCredentialService service = new MockExecutionCredentialService("test-secret", 3600);
        String token = service.issue("workspace", "mock-app", null);
        assertThat(service.validate(token, "workspace", "mock-app")).isPresent();
        assertThat(service.validate(token, "other-workspace", "mock-app")).isEmpty();
        assertThat(service.validate(token, "workspace", "other-app")).isEmpty();
        assertThat(service.validate("malformed", "workspace", "mock-app")).isEmpty();
        assertThat(service.validate(token + "x", "workspace", "mock-app")).isEmpty();
    }
}
