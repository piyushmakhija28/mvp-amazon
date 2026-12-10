package com.amazon.mvp.security;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.util.HexFormat;

/**
 * Hashes high-entropy opaque bearer tokens before persistence.
 */
public final class TokenHash {

    private TokenHash() {
    }

    /**
     * Computes a SHA-256 digest for a high-entropy opaque token.
     *
     * @param token raw opaque token
     * @return lowercase hexadecimal SHA-256 digest
     */
    public static String sha256(String token) {
        try {
            byte[] digest = MessageDigest.getInstance("SHA-256")
                    .digest(token.getBytes(StandardCharsets.UTF_8));
            return HexFormat.of().formatHex(digest);
        } catch (NoSuchAlgorithmException exception) {
            throw new IllegalStateException("SHA-256 is unavailable", exception);
        }
    }
}
