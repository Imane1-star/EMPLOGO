package com.emplogo.service;

import org.mindrot.jbcrypt.BCrypt;

import java.nio.charset.StandardCharsets;

public final class PasswordHasher {
    private static final int COST = 12;
    private static final int MIN_LENGTH = 12;
    private static final int MAX_BYTES = 72;

    public String hash(String password) {
        validate(password);
        return BCrypt.hashpw(password, BCrypt.gensalt(COST));
    }

    public boolean verify(String password, String hash) {
        if (password == null || hash == null || hash.isBlank()
                || password.getBytes(StandardCharsets.UTF_8).length > MAX_BYTES
                || !hash.matches("\\$2a\\$\\d{2}\\$[./A-Za-z0-9]{53}")) {
            return false;
        }
        try {
            return BCrypt.checkpw(password, hash);
        } catch (IllegalArgumentException e) {
            return false;
        }
    }

    public void validate(String password) {
        if (password == null || password.length() < MIN_LENGTH) {
            throw new IllegalArgumentException("Le mot de passe doit contenir au moins 12 caractères.");
        }
        if (password.getBytes(StandardCharsets.UTF_8).length > MAX_BYTES) {
            throw new IllegalArgumentException("Le mot de passe dépasse la longueur maximale acceptée.");
        }
    }
}
