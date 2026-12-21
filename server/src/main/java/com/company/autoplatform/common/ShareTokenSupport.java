package com.company.autoplatform.common;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.security.SecureRandom;
import java.time.LocalDateTime;
import java.util.Base64;
import java.util.HexFormat;

/**
 * Shared token helpers for report share links.
 */
public final class ShareTokenSupport {

    private static final SecureRandom SECURE_RANDOM = new SecureRandom();
    private static final int TOKEN_BYTES = 32;
    private static final int DEFAULT_EXPIRES_IN_DAYS = 7;
    private static final int MAX_EXPIRES_IN_DAYS = 365;

    private ShareTokenSupport() {
    }

    public static String generateRawToken(String prefix) {
        byte[] bytes = new byte[TOKEN_BYTES];
        SECURE_RANDOM.nextBytes(bytes);
        return prefix + Base64.getUrlEncoder().withoutPadding().encodeToString(bytes);
    }

    public static String sha256(String value) {
        try {
            MessageDigest digest = MessageDigest.getInstance("SHA-256");
            return HexFormat.of().formatHex(digest.digest(value.getBytes(StandardCharsets.UTF_8)));
        } catch (NoSuchAlgorithmException exception) {
            throw new IllegalStateException("SHA-256 is not available", exception);
        }
    }

    /**
     * Resolves a share expiry from the caller supplied day count.
     * Null uses the default duration; zero or negative means never expires; values are capped at 365 days.
     */
    public static LocalDateTime resolveExpiresAt(Integer expiresInDays, LocalDateTime now) {
        return resolveExpiresAt(expiresInDays, now, DEFAULT_EXPIRES_IN_DAYS);
    }

    public static LocalDateTime resolveExpiresAt(Integer expiresInDays, LocalDateTime now, int defaultDays) {
        if (expiresInDays == null) {
            return now.plusDays(defaultDays);
        }
        if (expiresInDays <= 0) {
            return null;
        }
        return now.plusDays(Math.min(expiresInDays, MAX_EXPIRES_IN_DAYS));
    }
}
