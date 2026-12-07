package com.emplogo.service;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

class PasswordHasherTest {
    private final PasswordHasher hasher = new PasswordHasher();

    @Test
    void hashesAndVerifiesPasswordsWithoutStoringPlaintext() {
        String password = "Correct-Horse_2026!";

        String hash = hasher.hash(password);

        assertNotEquals(password, hash);
        assertTrue(hash.startsWith("$2a$"));
        assertTrue(hasher.verify(password, hash));
        assertFalse(hasher.verify("Wrong-Horse_2026!", hash));
    }

    @Test
    void enforcesThePasswordLengthLimits() {
        assertThrows(IllegalArgumentException.class, () -> hasher.hash("short"));
        assertThrows(IllegalArgumentException.class, () -> hasher.hash("é".repeat(37)));
        assertFalse(hasher.verify("é".repeat(37), hasher.hash("Valid-Password_2026!")));
    }

    @Test
    void rejectsMalformedStoredHashes() {
        assertFalse(hasher.verify("Valid-Password_2026!", "not-a-bcrypt-hash"));
    }
}
