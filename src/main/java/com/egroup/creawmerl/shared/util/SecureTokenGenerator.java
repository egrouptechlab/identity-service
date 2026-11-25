package com.egroup.creawmerl.shared.util;

import lombok.experimental.UtilityClass;

import java.security.SecureRandom;
import java.util.Base64;

/**
 * Generates unguessable opaque tokens (not JWTs): session access and refresh tokens and single-use
 * reset tickets. Only their hashes are stored (see {@code Hashing}).
 */
@UtilityClass
public class SecureTokenGenerator {

    private static final SecureRandom SECURE_RANDOM = new SecureRandom();

    /** A new token: 32 random bytes, URL-safe Base64 without padding. */
    public String generate() {
        byte[] bytes = new byte[32];
        SECURE_RANDOM.nextBytes(bytes);
        return Base64.getUrlEncoder().withoutPadding().encodeToString(bytes);
    }
}
