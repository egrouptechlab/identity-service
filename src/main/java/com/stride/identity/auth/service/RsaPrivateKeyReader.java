package com.stride.identity.auth.service;

import java.security.GeneralSecurityException;
import java.security.KeyFactory;
import java.security.PrivateKey;
import java.security.interfaces.RSAPrivateKey;
import java.security.spec.PKCS8EncodedKeySpec;
import java.util.Base64;
import lombok.experimental.UtilityClass;

/**
 * Reads the signed-grants RSA private key from configuration. The key is PKCS#8 PEM text
 * ({@code -----BEGIN PRIVATE KEY----- ...}); real new lines and literal {@code \n} (common in
 * environment variables) are both accepted. A malformed or weak key stops the application at
 * startup rather than failing on the first request.
 */
@UtilityClass
class RsaPrivateKeyReader {

    static final int MINIMUM_KEY_BITS = 2048;
    private static final String PEM_BEGIN = "-----BEGIN PRIVATE KEY-----";
    private static final String PEM_END = "-----END PRIVATE KEY-----";
    private static final String ESCAPED_NEW_LINE = "\\n";
    private static final String CONFIG_PROPERTY = "stride.auth.signed-grants.private-key";

    /** The key, or {@code null} when {@code pem} is empty (signing is then unavailable). */
    static PrivateKey readOrNull(final String pem) {
        if (pem == null || pem.isBlank()) {
            return null;
        }
        try {
            PrivateKey key = KeyFactory.getInstance("RSA").generatePrivate(new PKCS8EncodedKeySpec(decodePem(pem)));
            requireStrongRsaKey(key);
            return key;
        } catch (GeneralSecurityException | IllegalArgumentException e) {
            throw new IllegalStateException(CONFIG_PROPERTY + " must be a PKCS#8 RSA private key of at least "
                    + MINIMUM_KEY_BITS + " bits.", e);
        }
    }

    private static byte[] decodePem(final String pem) {
        String base64Body = pem.replace(PEM_BEGIN, "")
                .replace(PEM_END, "")
                .replace(ESCAPED_NEW_LINE, "")
                .replaceAll("\\s", "");
        return Base64.getDecoder().decode(base64Body);
    }

    private static void requireStrongRsaKey(final PrivateKey key) {
        if (!(key instanceof RSAPrivateKey rsaKey) || rsaKey.getModulus().bitLength() < MINIMUM_KEY_BITS) {
            throw new IllegalArgumentException("Signed grants need an RSA key of at least " + MINIMUM_KEY_BITS + " bits.");
        }
    }
}
