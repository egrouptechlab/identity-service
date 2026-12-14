package com.stride.identity.shared.util;

import java.security.SecureRandom;
import java.util.Base64;
import java.util.HexFormat;
import lombok.experimental.UtilityClass;

/** Cryptographically random values for tokens, secrets and generated passwords. */
@UtilityClass
public class RandomTokens {

    private static final SecureRandom RANDOM = new SecureRandom();
    /** Excludes characters easily confused when read off an SMS or email: 0/O, 1/l/I. */
    private static final String PASSWORD_CHARS = "ABCDEFGHJKMNPQRSTUVWXYZabcdefghijkmnpqrstuvwxyz23456789!@#%";

    /** {@code byteCount} random bytes as URL-safe Base64 without padding. */
    public static String urlSafe(final int byteCount) {
        return Base64.getUrlEncoder().withoutPadding().encodeToString(randomBytes(byteCount));
    }

    /** A random initial password of {@code length} characters, readable off a screen or SMS. */
    public static String password(final int length) {
        StringBuilder password = new StringBuilder(length);
        for (int i = 0; i < length; i++) {
            password.append(PASSWORD_CHARS.charAt(RANDOM.nextInt(PASSWORD_CHARS.length())));
        }
        return password.toString();
    }

    /** {@code length} random digits, for a code read off an SMS or email. */
    public static String digits(final int length) {
        StringBuilder digits = new StringBuilder(length);
        for (int i = 0; i < length; i++) {
            digits.append(RANDOM.nextInt(10));
        }
        return digits.toString();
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
