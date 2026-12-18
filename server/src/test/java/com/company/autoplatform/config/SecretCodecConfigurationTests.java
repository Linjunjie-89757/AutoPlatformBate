package com.company.autoplatform.config;

import com.company.autoplatform.ai.AiSecretCodec;
import com.company.autoplatform.common.BadRequestException;
import com.company.autoplatform.platformadmin.PlatformMailSecretCodec;
import com.company.autoplatform.settings.DbConnectionCrypto;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.NullAndEmptySource;
import org.junit.jupiter.params.provider.ValueSource;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class SecretCodecConfigurationTests {

    @ParameterizedTest
    @NullAndEmptySource
    @ValueSource(strings = {" ", "\t\r\n"})
    void rejectsMissingAiSecret(String secret) {
        assertThatThrownBy(() -> new AiSecretCodec(secret))
                .isInstanceOf(IllegalStateException.class)
                .hasMessage("app.ai.secret must not be blank");
    }

    @ParameterizedTest
    @NullAndEmptySource
    @ValueSource(strings = {" ", "\t\r\n"})
    void rejectsMissingDatabaseSecret(String secret) {
        assertThatThrownBy(() -> new DbConnectionCrypto(secret))
                .isInstanceOf(IllegalStateException.class)
                .hasMessage("app.crypto.secret must not be blank");
    }

    @ParameterizedTest
    @NullAndEmptySource
    @ValueSource(strings = {" ", "\t\r\n"})
    void rejectsMissingMailSecret(String secret) {
        assertThatThrownBy(() -> new PlatformMailSecretCodec(secret))
                .isInstanceOf(IllegalStateException.class)
                .hasMessage("app.crypto.secret must not be blank");
    }

    @Test
    void preservesAiSecretBytesAcrossCodecInstances() {
        String secret = " existing-ai-secret ";
        String encrypted = new AiSecretCodec(secret).encrypt("api-key");

        assertThat(new AiSecretCodec(secret).decrypt(encrypted)).isEqualTo("api-key");
        assertThatThrownBy(() -> new AiSecretCodec(secret.trim()).decrypt(encrypted))
                .isInstanceOf(BadRequestException.class);
    }

    @Test
    void preservesDatabaseSecretBytesAndLegacyPlaintext() {
        String secret = " existing-database-secret ";
        String encrypted = new DbConnectionCrypto(secret).encrypt("database-password");
        DbConnectionCrypto codec = new DbConnectionCrypto(secret);

        assertThat(codec.decrypt(encrypted)).isEqualTo("database-password");
        assertThat(codec.decrypt("legacy-password")).isEqualTo("legacy-password");
        assertThatThrownBy(() -> new DbConnectionCrypto(secret.trim()).decrypt(encrypted))
                .isInstanceOf(BadRequestException.class);
    }

    @Test
    void preservesMailSecretBytesAcrossCodecInstances() {
        String secret = " existing-mail-secret ";
        String encrypted = new PlatformMailSecretCodec(secret).encrypt("mail-password");

        assertThat(new PlatformMailSecretCodec(secret).decrypt(encrypted)).isEqualTo("mail-password");
        assertThatThrownBy(() -> new PlatformMailSecretCodec(secret.trim()).decrypt(encrypted))
                .isInstanceOf(BadRequestException.class);
    }
}
