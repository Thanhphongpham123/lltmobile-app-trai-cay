package com.example.foodappproject;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.SecureRandom;
import java.util.Locale;

/**
 * Hỗ trợ băm mật khẩu một chiều (SHA-256 + salt ngẫu nhiên + kéo giãn vòng lặp)
 * để tuyệt đối không lưu mật khẩu dạng plaintext trong bộ nhớ cục bộ Android.
 */
public final class PasswordSecurity {

    private static final String PREFIX = "sha256v1";
    private static final int ITERATIONS = 10000;
    private static final SecureRandom RANDOM = new SecureRandom();

    private PasswordSecurity() {}

    public static String hashPassword(String plainPassword) {
        if (plainPassword == null) {
            throw new IllegalArgumentException("Password must not be null");
        }
        byte[] salt = new byte[16];
        RANDOM.nextBytes(salt);
        String saltHex = toHex(salt);
        byte[] digest = stretch(saltHex, plainPassword);
        return PREFIX + "$" + saltHex + "$" + toHex(digest);
    }

    public static boolean verifyPassword(String plainPassword, String storedHash) {
        if (plainPassword == null || plainPassword.isEmpty() || storedHash == null) {
            return false;
        }
        String[] parts = storedHash.split("\\$");
        if (parts.length != 3 || !PREFIX.equals(parts[0])) {
            return false;
        }
        byte[] expected = fromHex(parts[2]);
        if (expected == null) {
            return false;
        }
        byte[] actual = stretch(parts[1], plainPassword);
        return MessageDigest.isEqual(expected, actual);
    }

    private static byte[] stretch(String saltHex, String plainPassword) {
        try {
            MessageDigest md = MessageDigest.getInstance("SHA-256");
            byte[] input = (saltHex + ":" + plainPassword).getBytes(StandardCharsets.UTF_8);
            byte[] hash = md.digest(input);
            for (int i = 1; i < ITERATIONS; i++) {
                md.reset();
                md.update(hash);
                md.update(saltHex.getBytes(StandardCharsets.UTF_8));
                hash = md.digest();
            }
            return hash;
        } catch (Exception e) {
            throw new IllegalStateException("SHA-256 unavailable", e);
        }
    }

    private static String toHex(byte[] bytes) {
        StringBuilder sb = new StringBuilder(bytes.length * 2);
        for (byte b : bytes) {
            sb.append(String.format(Locale.ROOT, "%02x", b & 0xff));
        }
        return sb.toString();
    }

    private static byte[] fromHex(String hex) {
        if (hex == null || (hex.length() % 2) != 0) return null;
        int len = hex.length() / 2;
        byte[] out = new byte[len];
        try {
            for (int i = 0; i < len; i++) {
                out[i] = (byte) Integer.parseInt(hex.substring(i * 2, i * 2 + 2), 16);
            }
            return out;
        } catch (NumberFormatException e) {
            return null;
        }
    }
}
