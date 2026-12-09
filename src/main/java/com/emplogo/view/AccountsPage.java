package com.emplogo.view;

import com.emplogo.Ctx;
import com.emplogo.controller.MainController;
import com.emplogo.model.CompteUtilisateur;
import com.emplogo.dao.Option;

import javafx.animation.PauseTransition;
import javafx.beans.property.SimpleStringProperty;
import javafx.beans.property.StringProperty;
import javafx.geometry.Insets;
import javafx.geometry.Pos;
import javafx.scene.Node;
import javafx.scene.control.ComboBox;
import javafx.scene.control.PasswordField;
import javafx.scene.control.TableColumn;
import javafx.scene.control.TableView;
import javafx.scene.control.TextField;
import javafx.scene.layout.HBox;
import javafx.scene.layout.Priority;
import javafx.scene.layout.VBox;
import javafx.util.Duration;

import java.time.format.DateTimeFormatter;
import java.util.List;
import java.util.Map;
import java.util.function.Consumer;

public final class AccountsPage {
    private static final DateTimeFormatter DATE_FORMAT = DateTimeFormatter.ofPattern("dd/MM/yyyy HH:mm");
    private static final Map<String, String> ROLE_LABELS = Map.of(
            "ADMIN", "Administrateur",
            "GESTIONNAIRE", "Responsable",
            "CHAUFFEUR", "Chauffeur");
    private static final Map<String, String> ROLE_CODES = Map.of(
            "Administrateur", "ADMIN",
            "Responsable", "GESTIONNAIRE",
            "Chauffeur", "CHAUFFEUR");

    private AccountsPage() {}

    public static Node build(Ctx ctx, MainController controller,
                             Consumer<Consumer<String>> registerSearchHandler) {
        TableView<CompteUtilisateur> table = new TableView<>();
        table.getStyleClass().add("data-table");
        table.setColumnResizePolicy(TableView.CONSTRAINED_RESIZE_POLICY);
        table.setPlaceholder(Ui.label("Aucun compte utilisateur.", "card-sub"));

        table.getColumns().add(column("Identifiant", 180, CompteUtilisateur::login));
        StringProperty searchQuery = new SimpleStringProperty("");
        table.getColumns().add(roleColumn(controller, searchQuery));
        table.getColumns().add(column("Dernière connexion", 170,
                account -> account.derniereConnexion() == null
                        ? "Jamais" : account.derniereConnexion().format(DATE_FORMAT)));
        table.getColumns().add(column("État", 100, account -> account.actif() ? "Actif" : "Désactivé"));

        TextField login = new TextField();
        login.setPromptText("Identifiant du compte");
        PasswordField password = new PasswordField();
        password.setPromptText("Mot de passe (12 caractères minimum)");
        ComboBox<String> role = Ui.combo("Responsable", "Chauffeur", "Administrateur");
        role.setPrefWidth(160);
        role.setMaxWidth(160);
        ComboBox<Option> chauffeurEmploye = new ComboBox<>();
        controller.chargerChauffeurs().stream()
                .filter(chauffeur -> "ACTIF".equals(chauffeur.getStatut()))
                .forEach(chauffeur -> chauffeurEmploye.getItems().add(
                        new Option(chauffeur.getIdEmploye(), chauffeur.getNomComplet())));
        chauffeurEmploye.setPromptText("Employé chauffeur");
        chauffeurEmploye.setPrefWidth(190);
        chauffeurEmploye.setMaxWidth(190);
        chauffeurEmploye.setVisible(false);
        chauffeurEmploye.setManaged(false);
        ComboBox<Option> linkedEmployee = new ComboBox<>();
        controller.chargerChauffeurs().stream()
                .filter(chauffeur -> "ACTIF".equals(chauffeur.getStatut()))
                .forEach(chauffeur -> linkedEmployee.getItems().add(
                        new Option(chauffeur.getIdEmploye(), chauffeur.getNomComplet())));
        linkedEmployee.setPromptText("Associer à un employé chauffeur");
        linkedEmployee.setPrefWidth(210);
        linkedEmployee.setMaxWidth(210);
        linkedEmployee.setVisible(false);
        linkedEmployee.setManaged(false);
        var linkDriver = Ui.button("Lier le compte", "secondary", null, () -> {
            CompteUtilisateur account = table.getSelectionModel().getSelectedItem();
            Option employee = linkedEmployee.getValue();
            if (account != null && employee != null
                    && controller.lierCompteChauffeur(account.id(), employee.id())) {
                linkedEmployee.getSelectionModel().clearSelection();
                refresh(table, controller, searchQuery.get());
            }
        });
        linkDriver.setVisible(false);
        linkDriver.setManaged(false);
        role.valueProperty().addListener((obs, oldRole, newRole) -> {
            boolean driver = "Chauffeur".equals(newRole);
            chauffeurEmploye.setVisible(driver);
            chauffeurEmploye.setManaged(driver);
        });
        HBox createForm = new HBox(10, login, password, role, chauffeurEmploye,
                Ui.button("Créer le compte", "primary", "plus", () -> {
                    boolean driver = "CHAUFFEUR".equals(ROLE_CODES.get(role.getValue()));
                    Integer employeeId = driver && chauffeurEmploye.getValue() != null
                            ? chauffeurEmploye.getValue().id() : null;
                    if (controller.creerCompte(login.getText(), ROLE_CODES.get(role.getValue()),
                            password.getText(), employeeId)) {
                        login.clear();
                        password.clear();
                        chauffeurEmploye.getSelectionModel().clearSelection();
                        refresh(table, controller, searchQuery.get());
                    }
                }));
        createForm.setAlignment(Pos.CENTER_LEFT);
        HBox.setHgrow(login, Priority.ALWAYS);
        HBox.setHgrow(password, Priority.ALWAYS);

        PasswordField resetPassword = new PasswordField();
        resetPassword.setPromptText("Nouveau mot de passe pour le compte sélectionné");
        var selectedLabel = Ui.label("Sélectionnez un compte", "card-sub");
        var toggleState = Ui.button("Activer / désactiver", "secondary", null, null);
        var reset = Ui.button("Réinitialiser le mot de passe", "secondary", null, null);
        PauseTransition debounce = new PauseTransition(Duration.millis(250));
        debounce.setOnFinished(event -> refresh(table, controller, searchQuery.get()));
        registerSearchHandler.accept(query -> {
            searchQuery.set(query == null ? "" : query);
            debounce.playFromStart();
        });
        toggleState.setDisable(true);
        reset.setDisable(true);

        table.getSelectionModel().selectedItemProperty().addListener((observable, oldAccount, account) -> {
            boolean selected = account != null;
            selectedLabel.setText(selected ? account.login() + " — "
                    + ROLE_LABELS.getOrDefault(account.role(), account.role()) : "Sélectionnez un compte");
            toggleState.setText(selected && account.actif() ? "Désactiver le compte" : "Activer le compte");
            toggleState.setDisable(!selected);
            reset.setDisable(!selected);
            boolean driverAccount = selected && "CHAUFFEUR".equals(account.role());
            linkedEmployee.setVisible(driverAccount);
            linkedEmployee.setManaged(driverAccount);
            linkDriver.setVisible(driverAccount);
            linkDriver.setManaged(driverAccount);
        });
        toggleState.setOnAction(event -> {
            CompteUtilisateur account = table.getSelectionModel().getSelectedItem();
            if (account != null && controller.definirCompteActif(account.id(), !account.actif())) {
                refresh(table, controller, searchQuery.get());
            }
        });
        reset.setOnAction(event -> {
            CompteUtilisateur account = table.getSelectionModel().getSelectedItem();
            if (account != null && controller.reinitialiserMotDePasse(account.id(), resetPassword.getText())) {
                resetPassword.clear();
                refresh(table, controller, searchQuery.get());
            }
        });

        HBox selectedActions = new HBox(10, selectedLabel, Ui.spacer(), linkedEmployee, linkDriver, resetPassword, reset, toggleState);
        selectedActions.setAlignment(Pos.CENTER_LEFT);
        HBox.setHgrow(resetPassword, Priority.ALWAYS);

        VBox card = Ui.card(
                Ui.cardTitle("Gestion des comptes", "Création, rôles, activation et mots de passe", null, null),
                createForm, table, selectedActions);
        card.setSpacing(12);
        card.setPadding(new Insets(16));
        card.getStyleClass().add("main-card");
        refresh(table, controller, searchQuery.get());
        return Ui.page(card);
    }

    private static TableColumn<CompteUtilisateur, String> column(
            String title, double width, java.util.function.Function<CompteUtilisateur, String> value) {
        TableColumn<CompteUtilisateur, String> column = new TableColumn<>(title);
        column.setPrefWidth(width);
        column.setCellValueFactory(cell ->
                new SimpleStringProperty(value.apply(cell.getValue())));
        return column;
    }

    private static TableColumn<CompteUtilisateur, String> roleColumn(
            MainController controller, StringProperty searchQuery) {
        TableColumn<CompteUtilisateur, String> column = new TableColumn<>("Rôle");
        column.setPrefWidth(175);
        column.setCellValueFactory(cell ->
                new SimpleStringProperty(ROLE_LABELS.getOrDefault(cell.getValue().role(), cell.getValue().role())));
        column.setCellFactory(tableColumn -> new javafx.scene.control.TableCell<>() {
            private final ComboBox<String> roleChoice = Ui.combo("Administrateur", "Responsable", "Chauffeur");

            {
                roleChoice.setOnAction(event -> {
                    CompteUtilisateur account = getTableRow() == null ? null : getTableRow().getItem();
                    String code = ROLE_CODES.get(roleChoice.getValue());
                    if (account != null && code != null && !code.equals(account.role())) {
                        if (controller.changerRoleCompte(account.id(), code)) {
                            refresh(getTableView(), controller, searchQuery.get());
                        }
                    }
                });
            }

            @Override
            protected void updateItem(String item, boolean empty) {
                super.updateItem(item, empty);
                if (empty || item == null) {
                    setGraphic(null);
                    setText(null);
                    return;
                }
                roleChoice.setValue(item);
                setText(null);
                setGraphic(roleChoice);
            }
        });
        return column;
    }

    private static void refresh(TableView<CompteUtilisateur> table, MainController controller, String query) {
        List<CompteUtilisateur> accounts = controller.rechercherComptes(query);
        table.getItems().setAll(accounts);
    }
}
