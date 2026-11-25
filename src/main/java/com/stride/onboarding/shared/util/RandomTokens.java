package com.stride.onboarding.shared.util;

import java.security.SecureRandom;
import java.util.Base64;
import java.util.HexFormat;

/** Cryptographically random values for tokens, secrets and generated passwords. */
public final class RandomTokens {

    private static final SecureRandom RANDOM = new SecureRandom();

    private RandomTokens() {
    }

    /** {@code byteCount} random bytes as URL-safe Base64 without padding. */
    public static String urlSafe(final int byteCount) {
        return Base64.getUrlEncoder().withoutPadding().encodeToString(randomBytes(byteCount));
    }

    /** {@code byteCount} random bytes as lower-case hex. */
    public static String hex(final int byteCount) {
        return HexFormat.of().formatHex(randomBytes(byteCount));
    }

    private static byte[] randomBytes(final int byteCount) {
        byte[] bytes = new byte[byteCount];
        RANDOM.nextBytes(bytes);
        return bytes;
    }
}
