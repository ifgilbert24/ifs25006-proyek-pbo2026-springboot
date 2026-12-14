package org.delcom.ifs25006springbootpayroll;

import org.delcom.ifs25006springbootpayroll.adapter.security.TokenSigner;
import org.junit.jupiter.api.Test;

import java.nio.charset.StandardCharsets;
import java.time.Instant;
import java.util.OptionalInt;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

class TokenSignerTest {

    private final byte[] secret = "0123456789abcdef0123456789abcdef".getBytes(StandardCharsets.UTF_8);

    @Test
    void signsAndVerifiesValidToken() {
        TokenSigner signer = new TokenSigner(secret);
        Instant now = Instant.ofEpochSecond(1_700_000_000L);
        String token = signer.sign(42, now.plusSeconds(3600));

        OptionalInt uid = signer.verify(token, now);
        assertTrue(uid.isPresent());
        assertEquals(42, uid.getAsInt());
    }

    @Test
    void rejectsInvalidExpiredTamperedAndBadSecrets() {
        assertThrows(IllegalArgumentException.class, () -> new TokenSigner(null));
        assertThrows(IllegalArgumentException.class, () -> new TokenSigner("short".getBytes(StandardCharsets.UTF_8)));

        TokenSigner signer = new TokenSigner(secret);
        Instant now = Instant.ofEpochSecond(1_700_000_000L);
        String valid = signer.sign(7, now.plusSeconds(60));

        assertTrue(signer.verify(null, now).isEmpty());
        assertTrue(signer.verify("   ", now).isEmpty());
        assertTrue(signer.verify("v1.7.100", now).isEmpty());
        assertTrue(signer.verify("v2.7." + (now.getEpochSecond() + 60) + ".abc", now).isEmpty());
        assertTrue(signer.verify("v1.notnum." + (now.getEpochSecond() + 60) + ".abc", now).isEmpty());
        assertTrue(signer.verify(signer.sign(7, now), now).isEmpty());
        assertTrue(signer.verify(valid.substring(0, valid.length() - 1) + "X", now).isEmpty());

        assertThrows(IllegalStateException.class, () -> signer.hmacBase64Url("INVALID_HMAC", "payload"));
    }
}
