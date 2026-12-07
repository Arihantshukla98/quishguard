package com.quishguard.sentinel.util;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;

/**
 * Hash utilities — SHA-256 for URL cache keys and refresh token storage.
 */
public final class HashUtil {

    private HashUtil() {}

    /**
     * Compute SHA-256 hex string of the input.
     * Used as url_hash key in url_analysis_cache table.
     */
    public static String sha256Hex(String input) {
        try {
            MessageDigest digest = MessageDigest.getInstance("SHA-256");
            byte[] hash = digest.digest(input.getBytes(StandardCharsets.UTF_8));
            StringBuilder hex = new StringBuilder();
            for (byte b : hash) {
                hex.append(String.format("%02x", b));
            }
            return hex.toString();
        } catch (NoSuchAlgorithmException e) {
            throw new RuntimeException("SHA-256 not available", e);
        }
    }

    /**
     * Hash a refresh token before storing in DB — one-way hash for security.
     */
    public static String hashRefreshToken(String token) {
        return sha256Hex(token);
    }
}
