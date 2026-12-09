package com.emplogo.view;

import javafx.animation.PauseTransition;
import javafx.geometry.Insets;
import javafx.geometry.Pos;
import javafx.scene.Node;
import javafx.scene.control.Button;
import javafx.scene.control.ComboBox;
import javafx.scene.control.ContextMenu;
import javafx.scene.control.CustomMenuItem;
import javafx.scene.control.MenuItem;
import javafx.scene.control.SeparatorMenuItem;
import javafx.geometry.Side;
import javafx.scene.control.Label;
import javafx.scene.control.ScrollPane;
import javafx.scene.control.TextArea;
import javafx.scene.control.TextField;
import javafx.scene.control.Tooltip;
import javafx.scene.layout.BorderPane;
import javafx.scene.layout.ColumnConstraints;
import javafx.scene.layout.GridPane;
import javafx.scene.layout.HBox;
import javafx.scene.layout.Priority;
import javafx.scene.layout.Region;
import javafx.scene.layout.StackPane;
import javafx.scene.layout.VBox;
import javafx.util.Duration;

import java.util.ArrayList;
import java.util.List;
import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.util.Locale;
import java.util.function.Consumer;

import com.emplogo.Ctx;
import com.emplogo.Page;
import com.emplogo.controller.MainController;
import com.emplogo.model.SessionUtilisateur;

/** Fenêtre principale : barre latérale + en-tête + zone de contenu, avec modale et notifications. */
public class AppShell extends StackPane implements Ctx {
    private static final double SIDEBAR_EXPANDED_WIDTH = 245;
    private static final double SIDEBAR_COMPACT_WIDTH = 76;
    private static final double SIDEBAR_COMPACT_BREAKPOINT = 1180;
    private static final double HEADER_COMPACT_BREAKPOINT = 980;

    private final SessionUtilisateur user;
    private Page page;
    private final Runnable onLogout;
    private Consumer<String> activeSearch = query -> {};
    private final ContextMenu searchResults = new ContextMenu();
    private final PauseTransition globalSearchDebounce = new PauseTransition(Duration.millis(250));
    private String pendingGlobalQuery = "";

    // ✅ NOUVEAU : controller injecté
    private final MainController controller = new MainController(this);

    private final TextField searchField = new TextField();
    private HBox searchContainer;
    private Label notificationCount;
    private final Label todayDate = Ui.label("", "today-b");

    private final VBox navBox = new VBox(2);
    private final Label crumb = Ui.label("", "crumb");
    private final Label title = Ui.label("", "page-title");
    private final ScrollPane scroll = new ScrollPane();
    private final Button sidebarToggle = new Button();

    private final Label sideInitials = Ui.label("", "avatar-text");
    private final Label sideName = Ui.label("", "side-name");
    private final Label sideRole = Ui.label("", "side-role");
    private VBox sidebar;
    private HBox brandRow;
    private VBox brandDetails;
    private Label navSectionTitle;
    private HBox profileRow;
    private VBox profileDetails;
    private Button logoutButton;
    private boolean compactSidebar;
    private boolean sidebarOverride;
    private boolean narrowWindow;

    public AppShell(SessionUtilisateur user, Runnable onLogout) {
        this.user = user;
        this.onLogout = onLogout;

        searchField.textProperty().addListener((observable, oldValue, newValue) ->
                activeSearch.accept(newValue));
        BorderPane root = new BorderPane();
        root.setLeft(buildSidebar());
        root.setCenter(buildWorkspace());
        root.widthProperty().addListener((observable, oldWidth, newWidth) -> {
            boolean narrow = newWidth.doubleValue() < SIDEBAR_COMPACT_BREAKPOINT;
            if (narrow != narrowWindow) {
                narrowWindow = narrow;
                sidebarOverride = false;
                setSidebarCompact(narrow);
            }
        });
        getChildren().add(root);

        navigate(defaultPage());
    }

    // ------------------------------------------------------------------ barre latérale
    private Node buildSidebar() {
        StackPane logo = new StackPane(Ui.icon("buses", 20, "#190019"));
        logo.getStyleClass().add("logo-mark");
        logo.setMinSize(38, 38);
        logo.setPrefSize(38, 38);
        logo.setMaxSize(38, 38);

        brandDetails = new VBox(1,
                Ui.label("TransportPro", "brand-name"),
                Ui.label("Gestion des transports", "brand-sub"));
        brandRow = new HBox(12, logo, brandDetails);
        HBox brand = brandRow;
        brand.setAlignment(Pos.CENTER_LEFT);
        brand.setPadding(new Insets(0, 20, 0, 20));
        Ui.fixHeight(brand, 84);

        navSectionTitle = Ui.label("NAVIGATION", "nav-section");
        ScrollPane navScroll = new ScrollPane(navBox);
        navScroll.setFitToWidth(true);
        navScroll.setHbarPolicy(ScrollPane.ScrollBarPolicy.NEVER);
        navScroll.setVbarPolicy(ScrollPane.ScrollBarPolicy.AS_NEEDED);
        navScroll.setPannable(true);
        navScroll.setMinHeight(0);
        navScroll.getStyleClass().add("sidebar-nav-scroll");

        VBox nav = new VBox(6, navSectionTitle, navScroll);
        nav.setPadding(new Insets(8, 10, 8, 10));
        VBox.setVgrow(nav, Priority.ALWAYS);
        VBox.setVgrow(navScroll, Priority.ALWAYS);

        StackPane avatar = new StackPane(sideInitials);
        avatar.getStyleClass().add("avatar");
        avatar.setMinSize(32, 32);
        avatar.setPrefSize(32, 32);
        avatar.setMaxSize(32, 32);
        profileDetails = new VBox(1, sideName, sideRole);
        profileRow = new HBox(9, avatar, profileDetails);
        profileRow.setAlignment(Pos.CENTER_LEFT);

        logoutButton = new Button("Se déconnecter", Ui.icon("logout", 18, "#E5CFD9"));
        logoutButton.getStyleClass().add("logout-btn");
        logoutButton.setGraphicTextGap(8);
        logoutButton.setMaxWidth(Double.MAX_VALUE);
        logoutButton.setTooltip(new Tooltip("Se déconnecter"));
        logoutButton.setAccessibleText("Se déconnecter");
        logoutButton.setOnAction(e -> onLogout.run());

        VBox user = new VBox(11, profileRow, logoutButton);
        user.getStyleClass().add("sidebar-user");

        sidebar = new VBox(brand, nav, user);
        sidebar.getStyleClass().add("sidebar");
        sidebar.setMinWidth(SIDEBAR_EXPANDED_WIDTH);
        sidebar.setPrefWidth(SIDEBAR_EXPANDED_WIDTH);
        sidebar.setMaxWidth(SIDEBAR_EXPANDED_WIDTH);
        return sidebar;
    }

    private void refreshNav() {
        boolean driver = user.roleCode().equals("CHAUFFEUR");
        List<Page> items = new ArrayList<>();
        for (Page p : Page.values()) {
            if (canOpen(p)) items.add(p);
        }

        navBox.getChildren().clear();
        for (Page p : items) {
            boolean active = p == page;
            String text = (driver && p == Page.INCIDENTS) ? "Signaler un incident" : p.title;
            Button b = new Button(compactSidebar ? "" : text,
                    Ui.icon(p.icon, 20, active ? "#DFB6B2" : "#E5CFD9"));
            b.setGraphicTextGap(compactSidebar ? 0 : 11);
            b.setAlignment(compactSidebar ? Pos.CENTER : Pos.CENTER_LEFT);
            b.setMaxWidth(Double.MAX_VALUE);
            b.getStyleClass().add("nav-item");
            if (active) b.getStyleClass().add("active");
            b.setTooltip(new Tooltip(text));
            b.setOnAction(e -> navigate(p));
            navBox.getChildren().add(b);
        }

        sideInitials.setText(initials(user.login()));
        sideName.setText(user.login());
        sideRole.setText(user.roleLabel());
    }

    private void setSidebarCompact(boolean compact) {
        compactSidebar = compact;
        sidebar.setMinWidth(compact ? SIDEBAR_COMPACT_WIDTH : SIDEBAR_EXPANDED_WIDTH);
        sidebar.setPrefWidth(compact ? SIDEBAR_COMPACT_WIDTH : SIDEBAR_EXPANDED_WIDTH);
        sidebar.setMaxWidth(compact ? SIDEBAR_COMPACT_WIDTH : SIDEBAR_EXPANDED_WIDTH);
        sidebar.getStyleClass().remove("sidebar-compact");
        if (compact) sidebar.getStyleClass().add("sidebar-compact");

        brandDetails.setVisible(!compact);
        brandDetails.setManaged(!compact);
        brandRow.setAlignment(compact ? Pos.CENTER : Pos.CENTER_LEFT);
        brandRow.setPadding(compact ? Insets.EMPTY : new Insets(0, 20, 0, 20));
        navSectionTitle.setVisible(!compact);
        navSectionTitle.setManaged(!compact);
        profileDetails.setVisible(!compact);
        profileDetails.setManaged(!compact);
        profileRow.setAlignment(compact ? Pos.CENTER : Pos.CENTER_LEFT);
        logoutButton.setText(compact ? "" : "Se déconnecter");
        logoutButton.setGraphic(compact ? Ui.icon("logout", 18, "#E5CFD9") : null);
        logoutButton.setContentDisplay(compact
                ? javafx.scene.control.ContentDisplay.GRAPHIC_ONLY
                : javafx.scene.control.ContentDisplay.TEXT_ONLY);
        logoutButton.setAlignment(compact ? Pos.CENTER : Pos.CENTER_LEFT);

        Tooltip toggleTooltip = new Tooltip(compact
                ? "Agrandir la barre latérale"
                : "Réduire la barre latérale");
        sidebarToggle.setTooltip(toggleTooltip);
        sidebarToggle.setAccessibleText(toggleTooltip.getText());
        refreshNav();
    }

    private static String initials(String value) {
        String[] parts = value.trim().split("[\\s._-]+");
        StringBuilder result = new StringBuilder();
        for (String part : parts) {
            if (!part.isEmpty() && result.length() < 2) {
                result.append(Character.toUpperCase(part.charAt(0)));
            }
        }
        return result.toString();
    }

    // ------------------------------------------------------------------ en-tête + contenu
    private Node buildWorkspace() {
        VBox heading = new VBox(3, crumb, title);

        sidebarToggle.setGraphic(Ui.icon("menu", 20, "#522B5B"));
        sidebarToggle.getStyleClass().add("icon-btn");
        Tooltip initialToggleTooltip = new Tooltip("Réduire la barre latérale");
        sidebarToggle.setTooltip(initialToggleTooltip);
        sidebarToggle.setAccessibleText(initialToggleTooltip.getText());
        sidebarToggle.setOnAction(event -> {
            sidebarOverride = true;
            setSidebarCompact(!compactSidebar);
        });

        searchField.setPromptText("Rechercher…");
        searchField.setMaxWidth(Double.MAX_VALUE);
        HBox.setHgrow(searchField, Priority.ALWAYS);
        searchContainer = new HBox(8, Ui.icon("search", 16, "#854F6C"), searchField);
        searchContainer.setAlignment(Pos.CENTER_LEFT);
        searchContainer.getStyleClass().add("search");
        searchContainer.setMinWidth(150);
        searchContainer.setPrefWidth(255);
        searchContainer.setMaxWidth(255);

        VBox today = new VBox(1, Ui.label("Aujourd’hui", "today-sm"), todayDate);
        today.getStyleClass().add("today");

        StackPane bell = new StackPane(Ui.icon("bell", 20, "#522B5B"));
        bell.getStyleClass().add("notify");
        bell.setMinSize(38, 38);
        bell.setPrefSize(38, 38);
        bell.setMaxSize(38, 38);
        bell.setCursor(javafx.scene.Cursor.HAND);
        bell.setAccessibleText("Ouvrir les notifications");
        notificationCount = Ui.label("", "notify-count");
        notificationCount.setMouseTransparent(true);
        notificationCount.setVisible(false);
        notificationCount.setManaged(false);
        StackPane.setAlignment(notificationCount, Pos.TOP_RIGHT);
        StackPane.setMargin(notificationCount, new Insets(-4, -4, 0, 0));
        bell.getChildren().add(notificationCount);
        bell.setOnMouseClicked(event -> showNotifications(bell));
        refreshNotificationBadge();

        Label roleLabel = Ui.label(user.roleLabel(), "side-role");

        HBox tools = new HBox(14, searchContainer, today, bell, roleLabel);
        tools.setAlignment(Pos.CENTER_RIGHT);

        HBox header = new HBox(12, sidebarToggle, heading, Ui.spacer(), tools);
        header.setAlignment(Pos.CENTER_LEFT);
        header.getStyleClass().add("workspace-header");
        header.widthProperty().addListener((observable, oldWidth, newWidth) ->
                adaptHeader(newWidth.doubleValue(), searchContainer, today, bell, roleLabel, header));
        adaptHeader(header.getWidth(), searchContainer, today, bell, roleLabel, header);
        Ui.fixHeight(header, 76);

        scroll.setFitToWidth(true);
        scroll.getStyleClass().add("content");
        VBox.setVgrow(scroll, Priority.ALWAYS);

        return new VBox(header, scroll);
    }

    private void adaptHeader(double width, HBox search, VBox today, StackPane bell,
                             Label roleLabel, HBox header) {
        boolean compact = width < HEADER_COMPACT_BREAKPOINT;
        today.setVisible(!compact);
        today.setManaged(!compact);
        bell.setVisible(!compact);
        bell.setManaged(!compact);
        roleLabel.setVisible(!compact);
        roleLabel.setManaged(!compact);

        double searchWidth = Math.max(150, Math.min(255, width - (compact ? 520 : 780)));
        search.setMinWidth(searchWidth);
        search.setPrefWidth(searchWidth);
        search.setMaxWidth(searchWidth);

        boolean showBreadcrumb = width >= 820;
        crumb.setVisible(showBreadcrumb);
        crumb.setManaged(showBreadcrumb);
        if (compact) {
            if (!header.getStyleClass().contains("compact")) header.getStyleClass().add("compact");
        } else {
            header.getStyleClass().remove("compact");
        }
    }

    /** Construit un menu de notifications réellement actionnables. */
    private void showNotifications(StackPane bell) {
        ContextMenu menu = new ContextMenu();
        menu.getStyleClass().add("notification-menu");
        List<String> messages = controller.notifications();
        List<NotificationEntry> entries = new ArrayList<>();
        for (String message : messages) {
            String normalized = message.toLowerCase(Locale.FRENCH);
            if (normalized.contains("incident") && canOpen(Page.INCIDENTS)) {
                entries.add(new NotificationEntry("Incidents à traiter", message,
                        "incidents", Page.INCIDENTS));
            } else if (normalized.contains("bus") && canOpen(Page.BUSES)) {
                entries.add(new NotificationEntry("Bus à vérifier", message,
                        "buses", Page.BUSES));
            } else if (normalized.contains("trajet") && canOpen(Page.ASSIGNMENTS)) {
                entries.add(new NotificationEntry("Trajets à surveiller", message,
                        "assignments", Page.ASSIGNMENTS));
            }
        }

        MenuItem heading = new MenuItem("Notifications");
        heading.setDisable(true);
        menu.getItems().add(heading);
        menu.getItems().add(new SeparatorMenuItem());
        if (entries.isEmpty()) {
            Label emptyTitle = Ui.label("Tout est à jour", "notification-empty-title");
            Label emptyDetail = Ui.label("Aucune alerte nécessitant votre attention.",
                    "notification-description");
            VBox empty = new VBox(5, emptyTitle, emptyDetail);
            empty.setPadding(new Insets(12, 14, 12, 14));
            CustomMenuItem emptyItem = new CustomMenuItem(empty, false);
            emptyItem.setHideOnClick(false);
            menu.getItems().add(emptyItem);
        } else {
            for (NotificationEntry entry : entries) {
                StackPane icon = new StackPane(Ui.icon(entry.icon(), 17, "#854F6C"));
                icon.getStyleClass().add("notification-icon");
                VBox copy = new VBox(4,
                        Ui.label(entry.title(), "notification-title"),
                        Ui.label(entry.description(), "notification-description"));
                HBox row = new HBox(11, icon, copy, Ui.label("›", "notification-arrow"));
                row.setAlignment(Pos.CENTER_LEFT);
                row.setPadding(new Insets(10, 12, 10, 12));
                row.getStyleClass().add("notification-row");
                HBox.setHgrow(copy, Priority.ALWAYS);
                CustomMenuItem item = new CustomMenuItem(row, true);
                item.setOnAction(event -> navigate(entry.target()));
                menu.getItems().add(item);
            }
        }
        menu.show(bell, Side.BOTTOM, 0, 7);
        refreshNotificationBadge();
    }

    private void refreshNotificationBadge() {
        if (notificationCount == null) return;
        int count = 0;
        for (String message : controller.notifications()) {
            String normalized = message.toLowerCase(Locale.FRENCH);
            if ((normalized.contains("incident") && canOpen(Page.INCIDENTS))
                    || (normalized.contains("bus") && canOpen(Page.BUSES))
                    || (normalized.contains("trajet") && canOpen(Page.ASSIGNMENTS))) {
                count++;
            }
        }
        notificationCount.setText(count > 9 ? "9+" : Integer.toString(count));
        notificationCount.setVisible(count > 0);
        notificationCount.setManaged(count > 0);
    }

    private record NotificationEntry(String title, String description, String icon, Page target) {}

    @Override
    public String role() {
        return user.roleLabel();
    }

    @Override
    public boolean hasPermission(String permission) {
        return user.hasPermission(permission);
    }

    @Override
    public int accountId() {
        return user.idCompte();
    }

    /** Erreur : fenêtre bien visible (la notification verte est réservée aux succès). */
    @Override
    public void error(String message) {
        javafx.scene.control.Alert a = new javafx.scene.control.Alert(javafx.scene.control.Alert.AlertType.ERROR);
        a.setTitle("Erreur");
        a.setHeaderText(null);
        a.setContentText(message);
        a.getDialogPane().setMinHeight(Region.USE_PREF_SIZE);
        a.showAndWait();
    }

    @Override
    public void navigate(Page p) {
        if (!canOpen(p)) {
            error("Vous n’avez pas l’autorisation d’accéder à cette page.");
            p = defaultPage();
        }
        page = p;
        searchResults.hide();
        activeSearch = query -> {};
        searchField.clear();
        boolean searchable = supportsSearch(p);
        searchContainer.setVisible(searchable);
        searchContainer.setManaged(searchable);
        searchField.setDisable(false);
        searchField.setPromptText(searchable
                ? (p == Page.DASHBOARD ? "Rechercher dans l’application…"
                : "Rechercher dans " + p.title.toLowerCase(Locale.FRENCH) + "…")
                : "");
        todayDate.setText(LocalDate.now().format(DateTimeFormatter.ofPattern("d MMMM yyyy", Locale.FRENCH)));
        refreshNav();
        crumb.setText("TransportPro / " + p.title);
        title.setText(p.title);

        Node content = switch (p) {
            case DASHBOARD -> { activeSearch = this::globalSearch; yield DashboardPage.build(this, controller); }
            case EMPLOYEES, BUSES, DRIVERS, TRIPS, INCIDENTS ->
                    ListPages.build(p, this, controller, handler -> activeSearch = handler);
            case ASSIGNMENTS -> AssignmentsPage.build(this, controller, handler -> activeSearch = handler);
            case REGISTRATIONS -> RegistrationsPage.build(this, controller, handler -> activeSearch = handler);
            case ATTENDANCE -> AttendancePage.build(this, controller);
            case REPORTS -> ReportsPage.build(this, controller);
            case ACCOUNTS ->
                    AccountsPage.build(this, controller, handler -> activeSearch = handler);
            case ROLES -> RolesPage.build(this, controller);
            case PLANNING -> PlanningPage.build(this, controller);
        };
        scroll.setContent(content);
        scroll.setVvalue(0);
    }

    private static boolean supportsSearch(Page p) {
        return switch (p) {
            case DASHBOARD, EMPLOYEES, BUSES, DRIVERS, TRIPS, INCIDENTS, ACCOUNTS, ASSIGNMENTS, REGISTRATIONS -> true;
            default -> false;
        };
    }

    private void globalSearch(String query) {
        pendingGlobalQuery = query == null ? "" : query.trim();
        globalSearchDebounce.setOnFinished(event -> showGlobalSearchResults(pendingGlobalQuery));
        globalSearchDebounce.playFromStart();
    }

    private void showGlobalSearchResults(String query) {
        searchResults.hide();
        searchResults.getItems().clear();
        if (page != Page.DASHBOARD || query.length() < 2) return;

        controller.rechercherEmployes(query).stream().limit(4).forEach(employee ->
                addSearchResult("Employé • " + employee.getNomComplet(), Page.EMPLOYEES));
        controller.rechercherAffectations(query).stream().limit(4).forEach(assignment ->
                addSearchResult("Trajet T" + assignment.getIdAffectation() + " • "
                        + assignment.getNomLigne() + " • " + assignment.getDateTrajet(), Page.TRIPS));
        controller.rechercherIncidents(query).stream().limit(4).forEach(incident ->
                addSearchResult("Incident INC" + incident.getIdIncident() + " • "
                        + incident.getDescription(), Page.INCIDENTS));

        if (searchResults.getItems().isEmpty()) {
            MenuItem none = new MenuItem("Aucun résultat");
            none.setDisable(true);
            searchResults.getItems().add(none);
        }
        if (searchField.isFocused()) searchResults.show(searchField, Side.BOTTOM, 0, 4);
    }

    private void addSearchResult(String label, Page target) {
        MenuItem item = new MenuItem(label);
        item.setOnAction(event -> navigate(target));
        searchResults.getItems().add(item);
    }

    private Page defaultPage() {
        if (canOpen(Page.PLANNING)) return Page.PLANNING;
        if (canOpen(Page.DASHBOARD)) return Page.DASHBOARD;
        return java.util.Arrays.stream(Page.values()).filter(this::canOpen).findFirst()
                .orElseThrow(() -> new IllegalStateException("Aucune page n’est autorisée pour ce compte."));
    }

    private boolean canOpen(Page p) {
        return switch (p) {
            case DASHBOARD -> user.hasPermission("EMPLOYE_LIRE");
            case EMPLOYEES -> user.hasPermission("EMPLOYE_LIRE");
            case BUSES -> user.hasPermission("BUS_LIRE");
            case DRIVERS -> user.hasPermission("CHAUFFEUR_GERER");
            case TRIPS -> user.hasPermission("TRAJET_GERER");
            case ASSIGNMENTS -> user.hasPermission("AFFECTATION_GERER");
            case REGISTRATIONS -> user.hasPermission("INSCRIPTION_GERER")
                    || user.hasPermission("INSCRIPTION_CREER");
            case ATTENDANCE -> user.hasPermission("PRESENCE_SAISIR");
            case INCIDENTS -> user.hasPermission("INCIDENT_GERER")
                    || user.hasPermission("INCIDENT_DECLARER");
            case REPORTS -> user.hasPermission("RAPPORT_CONSULTER");
            case ACCOUNTS, ROLES -> user.hasPermission("COMPTE_GERER");
            case PLANNING -> user.hasPermission("PLANNING_CONSULTER");
        };
    }

    // ------------------------------------------------------------------ modale
    @Override
    public void openModal(String titleText) {
        StackPane overlay = new StackPane();
        overlay.getStyleClass().add("modal-backdrop");
        Runnable close = () -> getChildren().remove(overlay);

        Button x = new Button();
        x.setGraphic(Ui.icon("close", 18, "#522B5B"));
        x.getStyleClass().add("icon-btn");
        x.setOnAction(e -> close.run());
        HBox head = new HBox(new VBox(3, Ui.label("TRANSPORTPRO", "eyebrow"), Ui.label(titleText, "modal-title")), Ui.spacer(), x);
        head.setAlignment(Pos.CENTER_LEFT);
        head.getStyleClass().add("modal-head");

        // Formulaire de maquette : ce module n'est pas encore relié à la base, rien n'est enregistré.
        Label notice = Ui.label("Aperçu : ce formulaire n’est pas encore relié à la base de données. "
                + "Aucune donnée ne sera enregistrée.", "info-text");
        notice.setWrapText(true);
        HBox banner = new HBox(8, Ui.icon("incidents", 17, "#8A5A00"), notice);
        banner.getStyleClass().add("info-banner");
        banner.setAlignment(Pos.CENTER_LEFT);

        VBox body = new VBox(14, banner, formBody(titleText));
        body.getStyleClass().add("modal-body");

        HBox foot = new HBox(10, Ui.button("Fermer", "primary", null, close));
        foot.setAlignment(Pos.CENTER_RIGHT);
        foot.getStyleClass().add("modal-foot");

        VBox modal = new VBox(head, body, foot);
        modal.getStyleClass().add("modal");
        modal.setMinWidth(520);
        modal.setPrefWidth(520);
        modal.setMaxWidth(520);
        modal.setMaxHeight(Region.USE_PREF_SIZE);
        modal.setOnMouseClicked(e -> e.consume());

        overlay.getChildren().add(modal);
        overlay.setOnMouseClicked(e -> close.run());
        getChildren().add(overlay);
    }

    private Node formBody(String t) {
        GridPane g = new GridPane();
        g.setHgap(14);
        g.setVgap(14);
        ColumnConstraints a = new ColumnConstraints();
        a.setPercentWidth(50);
        ColumnConstraints b = new ColumnConstraints();
        b.setPercentWidth(50);
        g.getColumnConstraints().addAll(a, b);

        if (t.toLowerCase().contains("incident")) {
            g.add(Ui.field("Trajet", Ui.combo("T1 • Zone industrielle", "T2 • Taroudant Centre")), 0, 0);
            g.add(Ui.field("Type", Ui.combo("Retard", "Panne", "Autre")), 1, 0);
            TextArea d = new TextArea();
            d.setPromptText("Décrivez précisément l’incident...");
            d.setPrefRowCount(4);
            d.setWrapText(true);
            g.add(Ui.field("Description", d), 0, 1, 2, 1);
        } else {
            TextField nom = new TextField();
            nom.setPromptText("Saisir le nom");
            TextField tel = new TextField();
            tel.setPromptText("06 00 00 00 00");
            g.add(Ui.field("Nom complet", nom), 0, 0);
            g.add(Ui.field("Téléphone", tel), 1, 0);
            g.add(Ui.field("Point d’embarquement", Ui.combo("Taroudant Centre", "Oulad Teima", "Ait Iaazza")), 0, 1);
            g.add(Ui.field("Statut", Ui.combo("Actif", "Inactif")), 1, 1);
        }
        return g;
    }

    // ------------------------------------------------------------------ notification
    @Override
    public void toast(String message) {
        HBox t = new HBox(12,
                Ui.label("✓", "toast-icon"),
                new VBox(2, Ui.label("Opération réussie", "toast-title"), Ui.label(message, "toast-msg")));
        t.getStyleClass().add("toast");
        t.setAlignment(Pos.CENTER_LEFT);
        t.setMaxSize(Region.USE_PREF_SIZE, Region.USE_PREF_SIZE);
        StackPane.setAlignment(t, Pos.BOTTOM_RIGHT);
        StackPane.setMargin(t, new Insets(0, 24, 24, 0));
        getChildren().add(t);

        PauseTransition pause = new PauseTransition(Duration.seconds(2.8));
        pause.setOnFinished(e -> getChildren().remove(t));
        pause.play();
    }
}
