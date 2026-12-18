package com.company.autoplatform.webuiautomation;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Component;

import javax.crypto.Mac;
import javax.crypto.spec.SecretKeySpec;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.time.Clock;
import java.time.Instant;
import java.util.Base64;

@Component
public class LocalRunnerCollectValidationTokenService {

    private static final String HMAC_ALGORITHM = "HmacSHA256";
    private static final Base64.Encoder ENCODER = Base64.getUrlEncoder().withoutPadding();
    private static final Base64.Decoder DECODER = Base64.getUrlDecoder();

    private final byte[] secret;
    private final long ttlSeconds;
    private final Clock clock;

    @Autowired
    public LocalRunnerCollectValidationTokenService(
            @Value("${app.crypto.secret:${app.ai.secret:auto-platform-ai-secret}}") String secret,
            @Value("${app.web-ui.collect-validation-token-ttl-seconds:86400}") long ttlSeconds
    ) {
        this(secret, ttlSeconds, Clock.systemUTC());
    }

    LocalRunnerCollectValidationTokenService(String secret, long ttlSeconds, Clock clock) {
        this.secret = secret.getBytes(StandardCharsets.UTF_8);
        this.ttlSeconds = Math.max(60, ttlSeconds);
        this.clock = clock;
    }

    public String issue(Long taskId, String runnerId) {
        long issuedAt = Instant.now(clock).getEpochSecond();
        String encodedRunnerId = ENCODER.encodeToString(runnerId.getBytes(StandardCharsets.UTF_8));
        String payload = taskId + "\n" + encodedRunnerId + "\n" + issuedAt;
        return ENCODER.encodeToString(payload.getBytes(StandardCharsets.UTF_8)) + "."
                + ENCODER.encodeToString(sign(payload));
    }

    public boolean isValid(String token, Long taskId, String runnerId) {
        if (token == null || token.isBlank() || taskId == null || runnerId == null || runnerId.isBlank()) {
            return false;
        }
        try {
            String[] parts = token.trim().split("\\.", -1);
            if (parts.length != 2) {
                return false;
            }
            String payload = new String(DECODER.decode(parts[0]), StandardCharsets.UTF_8);
            byte[] signature = DECODER.decode(parts[1]);
            if (!MessageDigest.isEqual(sign(payload), signature)) {
                return false;
            }
            String[] fields = payload.split("\\n", -1);
            if (fields.length != 3 || !fields[0].equals(taskId.toString())) {
                return false;
            }
            String tokenRunnerId = new String(DECODER.decode(fields[1]), StandardCharsets.UTF_8);
            if (!tokenRunnerId.equals(runnerId)) {
                return false;
            }
            long issuedAt = Long.parseLong(fields[2]);
            long now = Instant.now(clock).getEpochSecond();
            return issuedAt <= now + 60 && now - issuedAt <= ttlSeconds;
        } catch (IllegalArgumentException exception) {
            return false;
        }
    }

    private byte[] sign(String payload) {
        try {
            Mac mac = Mac.getInstance(HMAC_ALGORITHM);
            mac.init(new SecretKeySpec(secret, HMAC_ALGORITHM));
            return mac.doFinal(payload.getBytes(StandardCharsets.UTF_8));
        } catch (Exception exception) {
            throw new IllegalStateException("Cannot create local Runner validation token", exception);
        }
    }
}
