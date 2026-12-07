package com.emplogo.service;

import com.emplogo.dao.AuthenticationDAO;
import com.emplogo.model.SessionUtilisateur;

import java.sql.SQLException;

public class AuthenticationService {
    private final AuthenticationDAO authenticationDAO;
    private final PasswordHasher passwordHasher;

    public AuthenticationService() {
        this(new AuthenticationDAO(), new PasswordHasher());
    }

    public AuthenticationService(AuthenticationDAO authenticationDAO, PasswordHasher passwordHasher) {
        this.authenticationDAO = authenticationDAO;
        this.passwordHasher = passwordHasher;
    }

    public SessionUtilisateur authenticate(String login, String password) throws SQLException {
        if (login == null || login.isBlank() || password == null) return null;
        AuthenticationDAO.Credentials credentials = authenticationDAO.findCredentials(login.trim());
        if (credentials == null || !credentials.active()
                || !isApplicationRole(credentials.roleCode())
                || !passwordHasher.verify(password, credentials.passwordHash())) {
            return null;
        }
        authenticationDAO.recordSuccessfulLogin(credentials.idCompte());
        return authenticationDAO.loadSession(credentials);
    }

    public boolean requiresAdministratorSetup() throws SQLException {
        return !authenticationDAO.hasActiveAdministrator();
    }

    public void createInitialAdministrator(String login, String password, String confirmation) throws SQLException {
        String normalizedLogin = normalizeLogin(login);
        if (password == null || !password.equals(confirmation)) {
            throw new IllegalArgumentException("Les deux mots de passe ne correspondent pas.");
        }
        passwordHasher.validate(password);
        authenticationDAO.bootstrapAdministrator(normalizedLogin, passwordHasher.hash(password));
    }

    private static String normalizeLogin(String login) {
        String normalized = login == null ? "" : login.trim();
        if (!normalized.matches("[A-Za-z0-9._-]{3,60}")) {
            throw new IllegalArgumentException("L'identifiant doit contenir de 3 à 60 caractères (lettres, chiffres, point, tiret ou soulignement).");
        }
        return normalized;
    }

    private static boolean isApplicationRole(String roleCode) {
        return "ADMIN".equals(roleCode) || "GESTIONNAIRE".equals(roleCode) || "CHAUFFEUR".equals(roleCode);
    }
}
