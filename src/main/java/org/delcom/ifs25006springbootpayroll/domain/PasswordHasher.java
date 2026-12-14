package org.delcom.ifs25006springbootpayroll.domain;

import org.delcom.ifs25006springbootpayroll.domain.exception.ValidationException;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.security.SecureRandom;
import java.util.HexFormat;

/**
 * Pengacak kata sandi berbasis SHA-256 bersalt acak 16 byte dan pembanding waktu konstan.
 */
public final class PasswordHasher {

    private static final String PREFIX = "sha256$";
    private static final SecureRandom RANDOM = new SecureRandom();
    private static final HexFormat HEX = HexFormat.of();

    private PasswordHasher() {
    }

    public static void validateNewPassword(String rawPassword) {
        if (rawPassword == null || rawPassword.length() < 8 || !hasLetterAndDigit(rawPassword)) {
            throw new ValidationException("Kata sandi minimal 8 karakter dan memuat huruf serta angka.");
        }
    }

    public static String hash(String rawPassword) {
        byte[] salt = new byte[16];
        RANDOM.nextBytes(salt);
        String saltHex = HEX.formatHex(salt);
        return PREFIX + saltHex + "$" + sha256Hex(saltHex, rawPassword);
    }

    public static boolean matches(String rawPassword, String storedHash) {
        if (rawPassword == null || storedHash == null || !storedHash.startsWith(PREFIX)) {
            return false;
        }
        int sep = storedHash.indexOf('$', PREFIX.length());
        if (sep <= PREFIX.length() || sep == storedHash.length() - 1) {
            return false;
        }
        String saltHex = storedHash.substring(PREFIX.length(), sep);
        String expectedHex = storedHash.substring(sep + 1);
        byte[] actual = sha256Hex(saltHex, rawPassword).getBytes(StandardCharsets.UTF_8);
        byte[] expected = expectedHex.getBytes(StandardCharsets.UTF_8);
        return MessageDigest.isEqual(actual, expected);
    }

    public static String generateTemporaryPassword() {
        String letters = "ABCDEFGHJKLMNPQRSTUVWXYZabcdefghjkmnpqrstuvwxyz";
        String digits = "23456789";
        StringBuilder sb = new StringBuilder(12);
        for (int i = 0; i < 8; i++) {
            sb.append(letters.charAt(RANDOM.nextInt(letters.length())));
        }
        for (int i = 0; i < 4; i++) {
            sb.append(digits.charAt(RANDOM.nextInt(digits.length())));
        }
        return sb.toString();
    }

    private static boolean hasLetterAndDigit(String s) {
        boolean letter = false;
        boolean digit = false;
        for (int i = 0; i < s.length(); i++) {
            char c = s.charAt(i);
            if (Character.isLetter(c)) {
                letter = true;
            } else if (Character.isDigit(c)) {
                digit = true;
            }
        }
        return letter && digit;
    }

    private static String sha256Hex(String saltHex, String rawPassword) {
        return digestHex("SHA-256", saltHex, rawPassword);
    }

    public static String digestHex(String algorithm, String saltHex, String rawPassword) {
        try {
            MessageDigest md = MessageDigest.getInstance(algorithm);
            byte[] digest = md.digest((saltHex + ":" + rawPassword).getBytes(StandardCharsets.UTF_8));
            return HEX.formatHex(digest);
        } catch (NoSuchAlgorithmException ex) {
            throw new IllegalStateException("Algoritma " + algorithm + " tidak tersedia.", ex);
        }
    }
}
