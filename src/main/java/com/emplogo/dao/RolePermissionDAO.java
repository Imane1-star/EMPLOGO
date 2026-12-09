package com.emplogo.dao;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

public class RolePermissionDAO {

    public record Permission(String code, String description) {}

    private static final List<String> APPLICATION_ROLES = List.of("ADMIN", "GESTIONNAIRE", "CHAUFFEUR");

    public List<Permission> findAllPermissions() throws SQLException {
        String sql = "SELECT code, description FROM permission ORDER BY id_permission";
        List<Permission> permissions = new ArrayList<>();
        try (Connection connection = DatabaseConnection.getConnection();
             PreparedStatement statement = connection.prepareStatement(sql);
             ResultSet result = statement.executeQuery()) {
            while (result.next()) {
                permissions.add(new Permission(result.getString("code"), result.getString("description")));
            }
        } catch (SQLException e) {
            throw DaoException.translate(e, null, null, "Impossible de charger les autorisations.");
        }
        return permissions;
    }

    public Map<String, Set<String>> loadRolePermissions() throws SQLException {
        Map<String, Set<String>> permissionsByRole = new LinkedHashMap<>();
        for (String role : APPLICATION_ROLES) permissionsByRole.put(role, new LinkedHashSet<>());

        String sql = """
                SELECT r.nom AS role_code, p.code AS permission_code
                FROM role r
                LEFT JOIN role_permission rp ON rp.id_role = r.id_role
                LEFT JOIN permission p ON p.id_permission = rp.id_permission
                WHERE r.nom IN ('ADMIN', 'GESTIONNAIRE', 'CHAUFFEUR')
                ORDER BY r.id_role, p.id_permission
                """;
        try (Connection connection = DatabaseConnection.getConnection();
             PreparedStatement statement = connection.prepareStatement(sql);
             ResultSet result = statement.executeQuery()) {
            while (result.next()) {
                String code = result.getString("permission_code");
                if (code != null) permissionsByRole.get(result.getString("role_code")).add(code);
            }
        } catch (SQLException e) {
            throw DaoException.translate(e, null, null, "Impossible de charger les rôles et autorisations.");
        }
        return permissionsByRole;
    }

    public void savePermissions(String roleCode, Set<String> permissionCodes) throws SQLException {
        if (!("GESTIONNAIRE".equals(roleCode) || "CHAUFFEUR".equals(roleCode))) {
            throw new IllegalArgumentException("Ce rôle ne peut pas être modifié.");
        }
        Set<String> codes = Set.copyOf(permissionCodes);
        if (codes.isEmpty() || codes.contains("COMPTE_GERER")) {
            throw new IllegalArgumentException(
                    "Un rôle non administrateur doit garder au moins une autorisation et ne peut pas gérer les comptes.");
        }
        DatabaseConnection.inTransaction(connection -> {
            int roleId = findRoleId(connection, roleCode);
            validatePermissionCodes(connection, codes);
            try (PreparedStatement delete = connection.prepareStatement(
                    "DELETE FROM role_permission WHERE id_role = ?")) {
                delete.setInt(1, roleId);
                delete.executeUpdate();
            }
            String insertSql = """
                    INSERT INTO role_permission (id_role, id_permission)
                    SELECT ?, id_permission FROM permission WHERE code = ?
                    """;
            try (PreparedStatement insert = connection.prepareStatement(insertSql)) {
                for (String code : codes) {
                    insert.setInt(1, roleId);
                    insert.setString(2, code);
                    if (insert.executeUpdate() != 1) {
                        throw new SQLException("Une autorisation sélectionnée n'existe plus.");
                    }
                }
            }
            return null;
        });
    }

    private int findRoleId(Connection connection, String roleCode) throws SQLException {
        try (PreparedStatement statement = connection.prepareStatement(
                "SELECT id_role FROM role WHERE nom = ? FOR UPDATE")) {
            statement.setString(1, roleCode);
            try (ResultSet result = statement.executeQuery()) {
                if (!result.next()) throw new SQLException("Le rôle choisi est introuvable.");
                return result.getInt("id_role");
            }
        }
    }

    private void validatePermissionCodes(Connection connection, Set<String> codes) throws SQLException {
        if (codes.isEmpty()) return;
        String placeholders = String.join(",", java.util.Collections.nCopies(codes.size(), "?"));
        String sql = "SELECT COUNT(*) FROM permission WHERE code IN (" + placeholders + ")";
        try (PreparedStatement statement = connection.prepareStatement(sql)) {
            int index = 1;
            for (String code : codes) statement.setString(index++, code);
            try (ResultSet result = statement.executeQuery()) {
                result.next();
                if (result.getInt(1) != codes.size()) {
                    throw new IllegalArgumentException("Une ou plusieurs autorisations ne sont pas reconnues.");
                }
            }
        }
    }
}
