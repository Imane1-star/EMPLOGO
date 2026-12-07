package com.emplogo.view;

import javafx.geometry.Insets;
import javafx.geometry.Pos;
import javafx.scene.Node;
import javafx.scene.control.Label;
import javafx.scene.control.PasswordField;
import javafx.scene.control.ScrollPane;
import javafx.scene.control.TextField;
import javafx.scene.layout.Priority;
import javafx.scene.layout.StackPane;
import javafx.scene.layout.VBox;

import java.sql.SQLException;

public final class FirstAdminSetupView extends VBox {

    @FunctionalInterface
    public interface SetupAction {
        void create(String login, String password, String confirmation) throws SQLException;
    }

    private final Label error = Ui.label("", "login-error-text");

    public FirstAdminSetupView(SetupAction action) {
        setPadding(Insets.EMPTY);

        TextField login = new TextField();
        login.setPromptText("Identifiant administrateur");
        PasswordField password = new PasswordField();
        password.setPromptText("Au moins 12 caractères");
        PasswordField confirmation = new PasswordField();
        confirmation.setPromptText("Confirmer le mot de passe");

        error.setWrapText(true);
        error.setVisible(false);
        error.setManaged(false);

        VBox form = Ui.card(
                Ui.label("Initialisation sécurisée", "page-title"),
                Ui.label("Créez le premier compte administrateur. Les comptes de démonstration restent désactivés.", "card-sub"),
                Ui.field("Identifiant", login),
                Ui.field("Mot de passe", password),
                Ui.field("Confirmation", confirmation),
                error,
                Ui.button("Créer l’administrateur", "primary", null, () -> {
                    error.setVisible(false);
                    error.setManaged(false);
                    try {
                        action.create(login.getText(), password.getText(), confirmation.getText());
                    } catch (IllegalArgumentException e) {
                        showError(e.getMessage());
                    } catch (SQLException e) {
                        showError("Impossible de créer le compte. Vérifiez que l’identifiant n’est pas déjà utilisé.");
                    }
                }));
        form.setSpacing(14);
        form.setPadding(new Insets(28));
        form.setMaxWidth(520);

        StackPane content = new StackPane(form);
        content.setPadding(new Insets(16));
        ScrollPane scroll = new ScrollPane(content);
        scroll.setFitToWidth(true);
        scroll.setPannable(true);
        scroll.setHbarPolicy(ScrollPane.ScrollBarPolicy.NEVER);
        scroll.getStyleClass().add("setup-scroll");
        VBox.setVgrow(scroll, Priority.ALWAYS);
        getChildren().add(scroll);
    }

    private void showError(String message) {
        error.setText(message);
        error.setVisible(true);
        error.setManaged(true);
    }
}
