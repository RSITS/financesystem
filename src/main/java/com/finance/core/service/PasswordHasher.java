package com.finance.core.service;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.util.HexFormat;

final class PasswordHasher {
    private PasswordHasher() {
    }

    static byte[] hash(String password) {
        try {
            return MessageDigest.getInstance("SHA-256")
                    .digest(password.getBytes(StandardCharsets.UTF_8));
        } catch (NoSuchAlgorithmException exception) {
            throw new IllegalStateException("Алгоритм SHA-256 недоступен", exception);
        }
    }

    static String hashToString(String password) {
        return HexFormat.of().formatHex(hash(password));
    }
}
