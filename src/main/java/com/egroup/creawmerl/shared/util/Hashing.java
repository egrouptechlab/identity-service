package com.egroup.creawmerl.shared.util;

import lombok.experimental.UtilityClass;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.util.HexFormat;
import java.util.Locale;

/**
 * Repeatable SHA-256 hashes for Redis lookup keys, so no token, username or email is stored in a
 * key. Not for passwords or codes, which use BCrypt: BCrypt is salted, so it can't be used to find
 * an entry again.
 */
@UtilityClass
public class Hashing {

    /** Lower-case hex SHA-256 of the UTF-8 bytes of {@code value}. */
    public String hashSha256(final String value) {
        try {
            byte[] digest = MessageDigest.getInstance("SHA-256").digest(value.getBytes(StandardCharsets.UTF_8));
            return HexFormat.of().formatHex(digest);
        } catch (NoSuchAlgorithmException e) {
            throw new IllegalStateException("SHA-256 is not available", e);
        }
    }

    /** SHA-256 of a trimmed, lower-cased identifier, so lookups ignore case as MySQL does. */
    public String hashIdentifier(final String value) {
        return hashSha256(value == null ? "" : value.trim().toLowerCase(Locale.ROOT));
    }
}
