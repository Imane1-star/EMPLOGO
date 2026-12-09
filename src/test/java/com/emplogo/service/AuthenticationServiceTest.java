package com.emplogo.service;

import com.emplogo.dao.AuthenticationDAO;
import com.emplogo.model.SessionUtilisateur;
import org.junit.jupiter.api.Test;

import java.sql.SQLException;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.*;

class AuthenticationServiceTest {

    @Test
    void authenticatesActiveAccountsAndReturnsDatabasePermissions() throws Exception {
        PasswordHasher hasher = new PasswordHasher();
        String hash = hasher.hash("Secure-Pass_2026!");
        FakeAuthenticationDAO dao = new FakeAuthenticationDAO(
                new AuthenticationDAO.Credentials(4, "gestionnaire", hash, true, "GESTIONNAIRE"));
        SessionUtilisateur expected = new SessionUtilisateur(
                4, "gestionnaire", "GESTIONNAIRE", Set.of("EMPLOYE_LIRE"));
        dao.session = expected;

        SessionUtilisateur session = new AuthenticationService(dao, hasher)
                .authenticate(" gestionnaire ", "Secure-Pass_2026!");

        assertEquals(expected, session);
        assertEquals(4, dao.lastLoginAccountId);
    }

    @Test
    void rejectsWrongPasswordsInactiveAccountsAndUnsupportedRoles() throws Exception {
        PasswordHasher hasher = new PasswordHasher();
        String hash = hasher.hash("Secure-Pass_2026!");
        FakeAuthenticationDAO dao = new FakeAuthenticationDAO(
                new AuthenticationDAO.Credentials(4, "account", hash, true, "GESTIONNAIRE"));
        AuthenticationService service = new AuthenticationService(dao, hasher);

        assertNull(service.authenticate("account", "incorrect"));
        assertEquals(-1, dao.lastLoginAccountId);

        dao.credentials = new AuthenticationDAO.Credentials(4, "account", hash, false, "GESTIONNAIRE");
        assertNull(service.authenticate("account", "Secure-Pass_2026!"));
        assertEquals(-1, dao.lastLoginAccountId);

        dao.credentials = new AuthenticationDAO.Credentials(4, "account", hash, true, "EMPLOYE");
        assertNull(service.authenticate("account", "Secure-Pass_2026!"));
        assertEquals(-1, dao.lastLoginAccountId);
    }

    @Test
    void bootstrapValidatesPasswordAndConfirmation() {
        FakeAuthenticationDAO dao = new FakeAuthenticationDAO(null);
        AuthenticationService service = new AuthenticationService(dao, new PasswordHasher());

        assertThrows(IllegalArgumentException.class,
                () -> service.createInitialAdministrator("admin", "Secure-Pass_2026!", "different"));
        assertThrows(IllegalArgumentException.class,
                () -> service.createInitialAdministrator("admin", "short", "short"));
        assertEquals(0, dao.bootstrapCalls);
    }

    private static final class FakeAuthenticationDAO extends AuthenticationDAO {
        private Credentials credentials;
        private SessionUtilisateur session;
        private int lastLoginAccountId = -1;
        private int bootstrapCalls;

        private FakeAuthenticationDAO(Credentials credentials) {
            this.credentials = credentials;
        }

        @Override
        public Credentials findCredentials(String login) {
            return credentials;
        }

        @Override
        public void recordSuccessfulLogin(int idCompte) {
            lastLoginAccountId = idCompte;
        }

        @Override
        public SessionUtilisateur loadSession(Credentials credentials) {
            return session;
        }

        @Override
        public void bootstrapAdministrator(String login, String passwordHash) throws SQLException {
            bootstrapCalls++;
            if (passwordHash.equals("Secure-Pass_2026!")) {
                throw new AssertionError("Plaintext password passed to persistence layer");
            }
        }
    }
}
