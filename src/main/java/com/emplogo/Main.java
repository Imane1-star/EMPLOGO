package com.emplogo;

import com.emplogo.view.*;
import com.emplogo.model.SessionUtilisateur;
import com.emplogo.service.AuthenticationService;

import javafx.application.Application;
import javafx.scene.Scene;
import javafx.scene.layout.StackPane;
import javafx.geometry.Rectangle2D;
import javafx.stage.Screen;
import javafx.stage.Stage;

import java.sql.SQLException;

public class Main extends Application {

    private Scene scene;
    private final AuthenticationService authenticationService = new AuthenticationService();
    private LoginView loginView;

    @Override
    public void start(Stage stage) {
        Rectangle2D screen = Screen.getPrimary().getVisualBounds();
        double minWidth = Math.min(800, screen.getWidth());
        double minHeight = Math.min(500, screen.getHeight());
        double width = Math.max(minWidth, Math.min(1280, screen.getWidth() * 0.9));
        double height = Math.max(minHeight, Math.min(820, screen.getHeight() * 0.9));

        scene = new Scene(new StackPane(), width, height);
        scene.getStylesheets().add(getClass().getResource("/styles.css").toExternalForm());
        stage.setTitle("TransportPro — Gestion du transport des employés");
        stage.setMinWidth(minWidth);
        stage.setMinHeight(minHeight);
        stage.setScene(scene);
        stage.setWidth(width);
        stage.setHeight(height);
        stage.centerOnScreen();
        stage.show();
        showLogin();
    }

    private void showLogin() {
        try {
            if (authenticationService.requiresAdministratorSetup()) {
                scene.setRoot(new FirstAdminSetupView(this::createInitialAdministrator));
                return;
            }
            loginView = new LoginView(this::authenticate);
            scene.setRoot(loginView);
        } catch (SQLException e) {
            loginView = new LoginView(this::authenticate);
            loginView.showError("Impossible de se connecter à la base de données. Vérifiez sa configuration.");
            scene.setRoot(loginView);
        }
    }

    private void authenticate(String login, String password) {
        try {
            SessionUtilisateur session = authenticationService.authenticate(login, password);
            if (session == null) {
                loginView.showError("Identifiant ou mot de passe incorrect, ou compte désactivé.");
                return;
            }
            scene.setRoot(new AppShell(session, this::showLogin));
        } catch (SQLException e) {
            loginView.showError("La connexion n’a pas pu être vérifiée. Vérifiez la base de données.");
        }
    }

    private void createInitialAdministrator(String login, String password, String confirmation) throws SQLException {
        authenticationService.createInitialAdministrator(login, password, confirmation);
        showLogin();
    }

    public static void main(String[] args) {
        launch(args);
    }
}

