package com.stride.identity.shared.util;


import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.util.HexFormat;
import lombok.experimental.UtilityClass;

//TODO: class name should be a descriptive noun
/** Repeatable SHA-256 hashes for Redis lookup keys, so no caller-supplied value is stored as-is. */
@UtilityClass
public class Hashing {

    /** Lower-case hex SHA-256 of the UTF-8 bytes of {@code value}. */
    public static String hashSha256(final String value) {
        try {
            byte[] digest = MessageDigest.getInstance("SHA-256").digest(value.getBytes(StandardCharsets.UTF_8));
            return HexFormat.of().formatHex(digest);
        } catch (NoSuchAlgorithmException e) {
            throw new IllegalStateException("SHA-256 is not available", e);
        }
    }
}
