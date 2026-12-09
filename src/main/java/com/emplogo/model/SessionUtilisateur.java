package com.emplogo.model;

import java.util.Set;

public record SessionUtilisateur(int idCompte, String login, String roleCode, Set<String> permissions) {
    public SessionUtilisateur {
        permissions = Set.copyOf(permissions);
    }

    public String roleLabel() {
        return switch (roleCode) {
            case "ADMIN" -> "Administrateur";
            case "GESTIONNAIRE" -> "Responsable";
            case "CHAUFFEUR" -> "Chauffeur";
            default -> roleCode;
        };
    }

    public boolean hasPermission(String permission) {
        return permissions.contains(permission);
    }
}
