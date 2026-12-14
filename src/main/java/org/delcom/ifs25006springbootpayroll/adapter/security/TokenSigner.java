package org.delcom.ifs25006springbootpayroll.adapter.security;

import javax.crypto.Mac;
import javax.crypto.spec.SecretKeySpec;
import java.nio.charset.StandardCharsets;
import java.security.GeneralSecurityException;
import java.security.MessageDigest;
import java.time.Instant;
import java.util.Base64;
import java.util.OptionalInt;

/**
 * Penanda tangan dan verifikator token cookie sesi menggunakan HMAC-SHA256 waktu konstan.
 */
public class TokenSigner {

    private static final String VERSION = "v1";
    private final byte[] secretKey;

    public TokenSigner(byte[] secretKey) {
        if (secretKey == null || secretKey.length < 32) {
            throw new IllegalArgumentException("Secret cookie minimal 32 byte.");
        }
        this.secretKey = secretKey.clone();
    }

    public String sign(int userId, Instant expiresAt) {
        String payload = VERSION + "." + userId + "." + expiresAt.getEpochSecond();
        String sig = hmacBase64Url("HmacSHA256", payload);
        return payload + "." + sig;
    }

    public OptionalInt verify(String token, Instant now) {
        if (token == null || token.isBlank()) {
            return OptionalInt.empty();
        }
        String[] parts = token.split("\\.");
        if (parts.length != 4 || !VERSION.equals(parts[0])) {
            return OptionalInt.empty();
        }
        try {
            int userId = Integer.parseInt(parts[1]);
            long expEpoch = Long.parseLong(parts[2]);
            if (expEpoch <= now.getEpochSecond()) {
                return OptionalInt.empty();
            }
            String payload = parts[0] + "." + parts[1] + "." + parts[2];
            byte[] expected = hmacBase64Url("HmacSHA256", payload).getBytes(StandardCharsets.UTF_8);
            byte[] actual = parts[3].getBytes(StandardCharsets.UTF_8);
            if (!MessageDigest.isEqual(expected, actual)) {
                return OptionalInt.empty();
            }
            return OptionalInt.of(userId);
        } catch (NumberFormatException ex) {
            return OptionalInt.empty();
        }
    }

    public String hmacBase64Url(String algorithm, String payload) {
        try {
            Mac mac = Mac.getInstance(algorithm);
            mac.init(new SecretKeySpec(secretKey, algorithm));
            byte[] sig = mac.doFinal(payload.getBytes(StandardCharsets.UTF_8));
            return Base64.getUrlEncoder().withoutPadding().encodeToString(sig);
        } catch (GeneralSecurityException ex) {
            throw new IllegalStateException("Gagal menghitung tanda tangan token.", ex);
        }
    }
}
