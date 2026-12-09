package com.emplogo.view;

import com.emplogo.Ctx;
import com.emplogo.controller.MainController;
import com.emplogo.dao.RolePermissionDAO.Permission;

import javafx.geometry.Insets;
import javafx.geometry.Pos;
import javafx.scene.Node;
import javafx.scene.control.CheckBox;
import javafx.scene.control.Label;
import javafx.scene.control.Tooltip;
import javafx.scene.layout.ColumnConstraints;
import javafx.scene.layout.GridPane;
import javafx.scene.layout.HBox;
import javafx.scene.layout.VBox;

import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

/** Matrice des autorisations : module × rôle × (Voir / Créer / Modifier / Supprimer). */
public final class RolesPage {
    private RolesPage() {}

    public static Node build(Ctx ctx, MainController controller) {
        List<Permission> permissions = controller.permissionsDisponibles();
        Map<String, Set<String>> permissionsByRole = controller.permissionsParRole();
        String[] roleCodes = {"ADMIN", "GESTIONNAIRE", "CHAUFFEUR"};
        String[] roleLabels = {"ADMINISTRATEUR", "RESPONSABLE", "CHAUFFEUR"};

        GridPane grid = new GridPane();
        double[] widths = {48, 17.3, 17.3, 17.4};
        for (double w : widths) {
            ColumnConstraints cc = new ColumnConstraints();
            cc.setPercentWidth(w);
            grid.getColumnConstraints().add(cc);
        }

        grid.add(cell(Ui.label("AUTORISATION", "th"), "perm-head"), 0, 0);
        for (int r = 0; r < roleCodes.length; r++) {
            grid.add(cell(Ui.label(roleLabels[r], "th"), "perm-head"), r + 1, 0);
        }

        for (int i = 0; i < permissions.size(); i++) {
            Permission permission = permissions.get(i);
            Label description = Ui.label(permission.description(), "person-name");
            description.setWrapText(true);
            grid.add(cell(description, "perm-row"), 0, i + 1);
            for (int r = 0; r < roleCodes.length; r++) {
                CheckBox checkbox = new CheckBox();
                checkbox.setSelected(permissionsByRole.getOrDefault(roleCodes[r], Set.of())
                        .contains(permission.code()));
                checkbox.setDisable("ADMIN".equals(roleCodes[r]));
                Tooltip.install(checkbox, new Tooltip(permission.code()));
                grid.add(cell(checkbox, "perm-row"), r + 1, i + 1);
            }
        }

        HBox heading = new HBox(new VBox(2,
                Ui.label("Matrice des autorisations", "card-h3"),
                Ui.label("Les changements sont enregistrés dans la base. Les droits administrateur restent fixes.",
                        "card-sub")));
        heading.setPadding(new Insets(0, 0, 8, 0));

        HBox actions = new HBox(10,
                Ui.button("Enregistrer Responsable", "primary", null,
                        () -> saveRole("GESTIONNAIRE", permissions, grid, controller)),
                Ui.button("Enregistrer Chauffeur", "secondary", null,
                        () -> saveRole("CHAUFFEUR", permissions, grid, controller)));
        actions.setAlignment(Pos.CENTER_RIGHT);

        VBox card = Ui.card(heading, grid, actions);
        card.getStyleClass().add("main-card");
        card.setSpacing(12);
        card.setPadding(new Insets(16));
        return Ui.page(card);
    }

    private static void saveRole(String roleCode, List<Permission> permissions, GridPane grid,
                                 MainController controller) {
        Set<String> selected = new LinkedHashSet<>();
        int column = "GESTIONNAIRE".equals(roleCode) ? 2 : 3;
        for (int row = 0; row < permissions.size(); row++) {
            Node node = findCell(grid, column, row + 1);
            if (node instanceof CheckBox checkbox && checkbox.isSelected()) {
                selected.add(permissions.get(row).code());
            }
        }
        controller.enregistrerPermissionsRole(roleCode, selected);
    }

    private static Node findCell(GridPane grid, int column, int row) {
        for (Node node : grid.getChildren()) {
            if (GridPane.getColumnIndex(node) == column && GridPane.getRowIndex(node) == row) return node;
        }
        return null;
    }

    private static HBox cell(Node content, String styleClass) {
        HBox h = new HBox(content);
        h.setAlignment(Pos.CENTER_LEFT);
        h.getStyleClass().add(styleClass);
        return h;
    }
}
