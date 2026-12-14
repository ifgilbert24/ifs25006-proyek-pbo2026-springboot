package org.delcom.ifs25006springbootpayroll;

import org.delcom.ifs25006springbootpayroll.adapter.security.FieldCipher;
import org.delcom.ifs25006springbootpayroll.adapter.security.NoopFieldCipher;
import org.junit.jupiter.api.Test;

import java.nio.charset.StandardCharsets;
import java.util.Base64;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

class FieldCipherTest {

    private final byte[] key1 = "0123456789abcdef0123456789abcdef".getBytes(StandardCharsets.UTF_8);
    private final byte[] key2 = "fedcba9876543210fedcba9876543210".getBytes(StandardCharsets.UTF_8);

    @Test
    void encryptsWithRandomIvAndDecryptsCorrectly() {
        FieldCipher cipher = new FieldCipher(key1);
        assertNull(cipher.encrypt(null));
        assertNull(cipher.decrypt(null));

        String c1 = cipher.encrypt("3171010101900001");
        String c2 = cipher.encrypt("3171010101900001");
        assertTrue(c1.startsWith("enc1:"));
        assertNotEquals(c1, c2);
        assertEquals("3171010101900001", cipher.decrypt(c1));
        assertEquals("3171010101900001", cipher.decrypt(c2));
        assertEquals("legacy-plain", cipher.decrypt("legacy-plain"));
    }

    @Test
    void rejectsTamperedWrongKeyInvalidLengthAndNoopPassThrough() {
        assertThrows(IllegalArgumentException.class, () -> new FieldCipher(null));
        assertThrows(IllegalArgumentException.class, () -> new FieldCipher(new byte[16]));

        FieldCipher cipher1 = new FieldCipher(key1);
        FieldCipher cipher2 = new FieldCipher(key2);
        String enc = cipher1.encrypt("1234567890");

        assertThrows(IllegalStateException.class, () -> cipher2.decrypt(enc));
        assertThrows(IllegalStateException.class, () -> cipher1.decrypt("enc1:!!!"));
        assertThrows(IllegalStateException.class, () -> cipher1.decrypt("enc1:" + Base64.getEncoder().encodeToString(new byte[8])));

        String raw = enc.substring("enc1:".length());
        byte[] decoded = Base64.getDecoder().decode(raw);
        decoded[decoded.length - 1] ^= 0x01;
        String tampered = "enc1:" + Base64.getEncoder().encodeToString(decoded);
        assertThrows(IllegalStateException.class, () -> cipher1.decrypt(tampered));
        assertThrows(IllegalStateException.class, () -> cipher1.encryptWith("abc", "BAD/ALGO/NONE"));

        NoopFieldCipher noop = new NoopFieldCipher();
        assertEquals("abc", noop.encrypt("abc"));
        assertEquals("abc", noop.decrypt("abc"));
    }
}
