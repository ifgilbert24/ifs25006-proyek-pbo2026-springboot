package org.delcom.ifs25006springbootpayroll;

import org.delcom.ifs25006springbootpayroll.domain.PasswordHasher;
import org.delcom.ifs25006springbootpayroll.domain.exception.ValidationException;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

class PasswordHasherTest {

    @Test
    void hashesSaltedSha256AndVerifiesConstantTime() {
        PasswordHasher.validateNewPassword("Rahasia123!");
        String h1 = PasswordHasher.hash("Rahasia123");
        String h2 = PasswordHasher.hash("Rahasia123");
        assertNotEquals(h1, h2);
        assertTrue(h1.startsWith("sha256$"));
        assertTrue(PasswordHasher.matches("Rahasia123", h1));
        assertFalse(PasswordHasher.matches("Salah123", h1));
        assertFalse(PasswordHasher.matches(null, h1));
        assertFalse(PasswordHasher.matches("Rahasia123", null));
        assertFalse(PasswordHasher.matches("Rahasia123", "plain"));
        assertFalse(PasswordHasher.matches("Rahasia123", "sha256$nosaltsep"));
        assertFalse(PasswordHasher.matches("Rahasia123", "sha256$$hash"));
        assertFalse(PasswordHasher.matches("Rahasia123", "sha256$salt$"));

        String temp = PasswordHasher.generateTemporaryPassword();
        assertEquals(12, temp.length());
        PasswordHasher.validateNewPassword(temp);
    }

    @Test
    void rejectsWeakPasswords() {
        assertThrows(ValidationException.class, () -> PasswordHasher.validateNewPassword(null));
        assertThrows(ValidationException.class, () -> PasswordHasher.validateNewPassword("Ab1"));
        assertThrows(ValidationException.class, () -> PasswordHasher.validateNewPassword("HanyaHurufSaja"));
        assertThrows(ValidationException.class, () -> PasswordHasher.validateNewPassword("1234567890"));
        assertThrows(IllegalStateException.class, () -> PasswordHasher.digestHex("TIDAK_ADA", "00", "abc"));
    }
}
