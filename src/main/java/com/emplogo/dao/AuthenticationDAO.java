package com.emplogo.dao;

import com.emplogo.model.SessionUtilisateur;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.util.HashSet;
import java.util.Set;

public class AuthenticationDAO {

    public record Credentials(int idCompte, String login, String passwordHash, boolean active, String roleCode) {}

    public Credentials findCredentials(String login) throws SQLException {
        String sql = """
                SELECT cu.id_compte, cu.login, cu.mot_de_passe_hash, cu.actif, r.nom AS role_code
                FROM compte_utilisateur cu
                JOIN role r ON r.id_role = cu.id_role
                WHERE cu.login = ?
                """;
        try (Connection connection = DatabaseConnection.getConnection();
             PreparedStatement statement = connection.prepareStatement(sql)) {
            statement.setString(1, login);
            try (ResultSet result = statement.executeQuery()) {
                if (!result.next()) return null;
                return new Credentials(result.getInt("id_compte"), result.getString("login"),
                        result.getString("mot_de_passe_hash"), result.getBoolean("actif"),
                        result.getString("role_code"));
            }
        } catch (SQLException e) {
            throw DaoException.translate(e, null, null, "Impossible de vérifier les identifiants.");
        }
    }

    public SessionUtilisateur loadSession(Credentials credentials) throws SQLException {
        String sql = """
                SELECT p.code
                FROM permission p
                JOIN role_permission rp ON rp.id_permission = p.id_permission
                JOIN role r ON r.id_role = rp.id_role
                WHERE r.nom = ?
                """;
        Set<String> permissions = new HashSet<>();
        try (Connection connection = DatabaseConnection.getConnection();
             PreparedStatement statement = connection.prepareStatement(sql)) {
            statement.setString(1, credentials.roleCode());
            try (ResultSet result = statement.executeQuery()) {
                while (result.next()) permissions.add(result.getString("code"));
            }
        } catch (SQLException e) {
            throw DaoException.translate(e, null, null, "Impossible de charger les autorisations du compte.");
        }
        return new SessionUtilisateur(credentials.idCompte(), credentials.login(),
                credentials.roleCode(), permissions);
    }

    public void recordSuccessfulLogin(int idCompte) throws SQLException {
        String sql = "UPDATE compte_utilisateur SET derniere_connexion = CURRENT_TIMESTAMP WHERE id_compte = ?";
        try (Connection connection = DatabaseConnection.getConnection();
             PreparedStatement statement = connection.prepareStatement(sql)) {
            statement.setInt(1, idCompte);
            if (statement.executeUpdate() != 1) throw new SQLException("Le compte n'existe plus.");
        } catch (SQLException e) {
            throw DaoException.translate(e, null, null, "Impossible d'enregistrer la connexion.");
        }
    }

    public boolean hasActiveAdministrator() throws SQLException {
        String sql = """
                SELECT 1
                FROM compte_utilisateur cu
                JOIN role r ON r.id_role = cu.id_role
                WHERE cu.actif = 1 AND r.nom = 'ADMIN'
                LIMIT 1
                """;
        try (Connection connection = DatabaseConnection.getConnection();
             PreparedStatement statement = connection.prepareStatement(sql);
             ResultSet result = statement.executeQuery()) {
            return result.next();
        } catch (SQLException e) {
            throw DaoException.translate(e, null, null, "Impossible de vérifier l'initialisation des comptes.");
        }
    }

    public void bootstrapAdministrator(String login, String passwordHash) throws SQLException {
        DatabaseConnection.inTransaction(connection -> {
            int adminRoleId = roleId(connection, "ADMIN");
            if (hasActiveAdministrator(connection)) {
                throw new SQLException("Un administrateur actif existe déjà.");
            }
            Integer reusableAccountId = findInactiveAdministrator(connection, adminRoleId);
            if (reusableAccountId == null) {
                String insert = """
                        INSERT INTO compte_utilisateur (login, mot_de_passe_hash, actif, id_role)
                        VALUES (?, ?, 1, ?)
                        """;
                try (PreparedStatement statement = connection.prepareStatement(insert)) {
                    statement.setString(1, login);
                    statement.setString(2, passwordHash);
                    statement.setInt(3, adminRoleId);
                    statement.executeUpdate();
                }
            } else {
                String update = """
                        UPDATE compte_utilisateur
                        SET login = ?, mot_de_passe_hash = ?, actif = 1, derniere_connexion = NULL
                        WHERE id_compte = ?
                        """;
                try (PreparedStatement statement = connection.prepareStatement(update)) {
                    statement.setString(1, login);
                    statement.setString(2, passwordHash);
                    statement.setInt(3, reusableAccountId);
                    statement.executeUpdate();
                }
            }
            return null;
        });
    }

    private boolean hasActiveAdministrator(Connection connection) throws SQLException {
        String sql = """
                SELECT 1 FROM compte_utilisateur cu
                JOIN role r ON r.id_role = cu.id_role
                WHERE cu.actif = 1 AND r.nom = 'ADMIN'
                LIMIT 1 FOR UPDATE
                """;
        try (PreparedStatement statement = connection.prepareStatement(sql);
             ResultSet result = statement.executeQuery()) {
            return result.next();
        }
    }

    private Integer findInactiveAdministrator(Connection connection, int adminRoleId) throws SQLException {
        String sql = """
                SELECT id_compte FROM compte_utilisateur
                WHERE id_role = ? AND actif = 0
                ORDER BY id_compte
                LIMIT 1 FOR UPDATE
                """;
        try (PreparedStatement statement = connection.prepareStatement(sql)) {
            statement.setInt(1, adminRoleId);
            try (ResultSet result = statement.executeQuery()) {
                return result.next() ? result.getInt("id_compte") : null;
            }
        }
    }

    private int roleId(Connection connection, String roleCode) throws SQLException {
        try (PreparedStatement statement = connection.prepareStatement(
                "SELECT id_role FROM role WHERE nom = ? FOR UPDATE")) {
            statement.setString(1, roleCode);
            try (ResultSet result = statement.executeQuery()) {
                if (!result.next()) throw new SQLException("Le rôle administrateur est absent de la base.");
                return result.getInt("id_role");
            }
        }
    }
}
