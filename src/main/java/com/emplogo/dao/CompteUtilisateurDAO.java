package com.emplogo.dao;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Timestamp;
import java.util.ArrayList;
import java.util.List;

import com.emplogo.model.CompteUtilisateur;

/** Accès aux comptes utilisateurs; les hachages ne sont jamais retournés aux vues. */
public class CompteUtilisateurDAO {

    private static final String SELECT = """
            SELECT cu.id_compte, cu.login, r.nom AS role, cu.derniere_connexion, cu.actif,
                   e.nom AS nom_employe, e.prenom AS prenom_employe
            FROM compte_utilisateur cu
            INNER JOIN role r ON r.id_role = cu.id_role
            LEFT JOIN employe e ON e.id_employe = cu.id_employe
            """;

    public List<CompteUtilisateur> findAll() throws SQLException {
        return query("", false);
    }

    public List<CompteUtilisateur> search(String text) throws SQLException {
        String query = text == null ? "" : text.trim();
        return query(query, !query.isEmpty());
    }

    private List<CompteUtilisateur> query(String text, boolean searching) throws SQLException {
        String[] tokens = searching ? text.split("\\s+") : new String[0];
        StringBuilder sql = new StringBuilder(SELECT);
        if (searching) {
            sql.append(" WHERE ");
            for (int i = 0; i < tokens.length; i++) {
                if (i > 0) sql.append(" AND ");
                sql.append("(cu.login LIKE ? ESCAPE '!' OR r.nom LIKE ? ESCAPE '!' ")
                   .append("OR e.nom LIKE ? ESCAPE '!' OR e.prenom LIKE ? ESCAPE '!')");
            }
        }
        sql.append(" ORDER BY cu.id_compte");

        List<CompteUtilisateur> comptes = new ArrayList<>();
        try (Connection connection = DatabaseConnection.getConnection();
             PreparedStatement statement = connection.prepareStatement(sql.toString())) {
            int parameter = 1;
            for (String token : tokens) {
                String pattern = "%" + token.replace("!", "!!").replace("%", "!%").replace("_", "!_") + "%";
                for (int i = 0; i < 4; i++) statement.setString(parameter++, pattern);
            }
            try (ResultSet result = statement.executeQuery()) {
                while (result.next()) {
                    Timestamp timestamp = result.getTimestamp("derniere_connexion");
                    comptes.add(new CompteUtilisateur(
                            result.getInt("id_compte"),
                            result.getString("login"),
                            result.getString("role"),
                            timestamp == null ? null : timestamp.toLocalDateTime(),
                            result.getBoolean("actif")));
                }
            }
        } catch (SQLException e) {
            throw DaoException.translate(e, null, null, "Impossible de charger les comptes utilisateurs.");
        }
        return comptes;
    }

    public void create(String login, String roleCode, String passwordHash) throws SQLException {
        create(login, roleCode, passwordHash, null);
    }

    public void create(String login, String roleCode, String passwordHash, Integer idEmploye) throws SQLException {
        requireApplicationRole(roleCode);
        if ("CHAUFFEUR".equals(roleCode) && (idEmploye == null || idEmploye <= 0)) {
            throw new SQLException("Sélectionnez l'employé associé au compte chauffeur.");
        }
        String sql = """
                INSERT INTO compte_utilisateur (login, mot_de_passe_hash, actif, id_role, id_employe)
                SELECT ?, ?, 1, id_role, ? FROM role WHERE nom = ?
                """;
        try (Connection connection = DatabaseConnection.getConnection();
             PreparedStatement statement = connection.prepareStatement(sql)) {
            statement.setString(1, login);
            statement.setString(2, passwordHash);
            if (idEmploye == null) statement.setNull(3, java.sql.Types.INTEGER);
            else statement.setInt(3, idEmploye);
            statement.setString(4, roleCode);
            if (statement.executeUpdate() != 1) throw new SQLException("Le rôle choisi est introuvable.");
        } catch (SQLException e) {
            throw DaoException.translate(e, "Cet identifiant existe déjà.", null,
                    "Impossible de créer le compte utilisateur.");
        }
    }

    /** Associe un compte chauffeur à l'employé qui possède la fiche chauffeur. */
    public void linkDriverEmployee(int accountId, int idEmploye) throws SQLException {
        String sql = """
                UPDATE compte_utilisateur cu
                JOIN role r ON r.id_role = cu.id_role
                JOIN chauffeur c ON c.id_employe = ?
                SET cu.id_employe = ?
                WHERE cu.id_compte = ? AND r.nom = 'CHAUFFEUR'
                """;
        try (Connection connection = DatabaseConnection.getConnection();
             PreparedStatement statement = connection.prepareStatement(sql)) {
            statement.setInt(1, idEmploye);
            statement.setInt(2, idEmploye);
            statement.setInt(3, accountId);
            if (statement.executeUpdate() != 1) {
                throw new SQLException("Vérifiez que le compte possède le rôle Chauffeur et que l'employé est enregistré comme chauffeur.");
            }
        } catch (SQLException e) {
            throw DaoException.translate(e, null, null, "Impossible d'associer le compte au chauffeur.");
        }
    }

    public void resetPassword(int accountId, String passwordHash) throws SQLException {
        String sql = "UPDATE compte_utilisateur SET mot_de_passe_hash = ? WHERE id_compte = ?";
        try (Connection connection = DatabaseConnection.getConnection();
             PreparedStatement statement = connection.prepareStatement(sql)) {
            statement.setString(1, passwordHash);
            statement.setInt(2, accountId);
            if (statement.executeUpdate() != 1) throw new SQLException("Le compte n'existe plus.");
        } catch (SQLException e) {
            throw DaoException.translate(e, null, null, "Impossible de modifier le mot de passe.");
        }
    }

    public void setRole(int accountId, String roleCode) throws SQLException {
        requireApplicationRole(roleCode);
        DatabaseConnection.inTransaction(connection -> {
            lockAdministratorRole(connection);
            String accountSql = """
                    SELECT cu.actif, cu.mot_de_passe_hash, r.nom AS role_code
                    FROM compte_utilisateur cu JOIN role r ON r.id_role = cu.id_role
                    WHERE cu.id_compte = ? FOR UPDATE
                    """;
            boolean active;
            String currentRole;
            try (PreparedStatement statement = connection.prepareStatement(accountSql)) {
                statement.setInt(1, accountId);
                try (ResultSet result = statement.executeQuery()) {
                    if (!result.next()) throw new SQLException("Le compte n'existe plus.");
                    active = result.getBoolean("actif");
                    currentRole = result.getString("role_code");
                }
            }
            if (active && "ADMIN".equals(currentRole) && !"ADMIN".equals(roleCode)
                    && activeAdministratorCount(connection) <= 1) {
                throw new SQLException("Le dernier administrateur actif ne peut pas perdre son rôle.");
            }
            String sql = """
                    UPDATE compte_utilisateur cu
                    JOIN role r ON r.nom = ?
                    SET cu.id_role = r.id_role
                    WHERE cu.id_compte = ?
                    """;
            try (PreparedStatement statement = connection.prepareStatement(sql)) {
                statement.setString(1, roleCode);
                statement.setInt(2, accountId);
                if (statement.executeUpdate() != 1) throw new SQLException("Le rôle choisi est introuvable.");
            }
            return null;
        });
    }

    public void setActive(int accountId, boolean active) throws SQLException {
        DatabaseConnection.inTransaction(connection -> {
            lockAdministratorRole(connection);
            String accountSql = """
                    SELECT cu.actif, cu.mot_de_passe_hash, r.nom AS role_code
                    FROM compte_utilisateur cu JOIN role r ON r.id_role = cu.id_role
                    WHERE cu.id_compte = ? FOR UPDATE
                    """;
            boolean wasActive;
            String roleCode;
            String passwordHash;
            try (PreparedStatement statement = connection.prepareStatement(accountSql)) {
                statement.setInt(1, accountId);
                try (ResultSet result = statement.executeQuery()) {
                    if (!result.next()) throw new SQLException("Le compte n'existe plus.");
                    wasActive = result.getBoolean("actif");
                    roleCode = result.getString("role_code");
                    passwordHash = result.getString("mot_de_passe_hash");
                }
            }
            if (active && "!RESET_REQUIRED!".equals(passwordHash)) {
                throw new SQLException("Réinitialisez le mot de passe avant d’activer ce compte.");
            }
            if (!active && wasActive && "ADMIN".equals(roleCode) && activeAdministratorCount(connection) <= 1) {
                throw new SQLException("Le dernier administrateur actif ne peut pas être désactivé.");
            }
            try (PreparedStatement statement = connection.prepareStatement(
                    "UPDATE compte_utilisateur SET actif = ? WHERE id_compte = ?")) {
                statement.setBoolean(1, active);
                statement.setInt(2, accountId);
                if (statement.executeUpdate() != 1) throw new SQLException("Le compte n'existe plus.");
            }
            return null;
        });
    }

    private static int activeAdministratorCount(Connection connection) throws SQLException {
        String sql = """
                SELECT COUNT(*) FROM compte_utilisateur cu
                JOIN role r ON r.id_role = cu.id_role
                WHERE cu.actif = 1 AND r.nom = 'ADMIN'
                """;
        try (PreparedStatement statement = connection.prepareStatement(sql);
             ResultSet result = statement.executeQuery()) {
            result.next();
            return result.getInt(1);
        }
    }

    private static void lockAdministratorRole(Connection connection) throws SQLException {
        try (PreparedStatement statement = connection.prepareStatement(
                "SELECT id_role FROM role WHERE nom = 'ADMIN' FOR UPDATE");
             ResultSet result = statement.executeQuery()) {
            if (!result.next()) throw new SQLException("Le rôle administrateur est absent de la base.");
        }
    }

    private static void requireApplicationRole(String roleCode) {
        if (!"ADMIN".equals(roleCode) && !"GESTIONNAIRE".equals(roleCode) && !"CHAUFFEUR".equals(roleCode)) {
            throw new IllegalArgumentException("Le rôle choisi n'est pas disponible dans l'application.");
        }
    }
}
