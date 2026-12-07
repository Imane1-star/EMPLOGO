package com.emplogo.view;

import javafx.geometry.Insets;
import javafx.geometry.Pos;
import javafx.scene.Node;
import javafx.scene.control.Button;
import javafx.scene.control.Label;
import javafx.scene.control.PasswordField;
import javafx.scene.control.TextField;
import javafx.scene.image.Image;
import javafx.scene.image.ImageView;
import javafx.scene.layout.ColumnConstraints;
import javafx.scene.layout.GridPane;
import javafx.scene.layout.HBox;
import javafx.scene.layout.Priority;
import javafx.scene.layout.Region;
import javafx.scene.layout.RowConstraints;
import javafx.scene.layout.StackPane;
import javafx.scene.layout.VBox;
import javafx.scene.shape.Rectangle;

import java.net.URL;
import java.util.function.BiConsumer;

/**
 * Page de connexion « EmployGo / EMPLOGO » (reproduit la maquette Figma).
 * Le logo est lu dans /images/emplogo.png (src/main/resources/images).
 * Seuls LoginView.java, styles.css (section « connexion ») et le dossier images changent.
 */
public class LoginView extends GridPane {

    private static final double CARD = 360;
    private final HBox error = new HBox(8, Ui.icon("incidents", 18, "#A92323"),
            Ui.label("Identifiant ou mot de passe incorrect. Accès refusé.", "login-error-text"));

    public LoginView(BiConsumer<String, String> onLogin) {
        ColumnConstraints c1 = new ColumnConstraints();
        c1.setPercentWidth(52.5);
        ColumnConstraints c2 = new ColumnConstraints();
        c2.setPercentWidth(47.5);
        RowConstraints r = new RowConstraints();
        r.setPercentHeight(100);
        r.setVgrow(Priority.ALWAYS);
        getColumnConstraints().addAll(c1, c2);
        getRowConstraints().add(r);

        Node visual = visual();
        Node loginPanel = panel(onLogin);
        add(visual, 0, 0);
        add(loginPanel, 1, 0);

        Runnable adaptLayout = () -> {
            boolean compact = getWidth() < 1000 || getHeight() < 650;
            visual.setVisible(!compact);
            visual.setManaged(!compact);
            c1.setPercentWidth(compact ? 0 : 52.5);
            c2.setPercentWidth(compact ? 100 : 47.5);
            GridPane.setColumnIndex(loginPanel, compact ? 0 : 1);
            GridPane.setColumnSpan(loginPanel, compact ? 2 : 1);
            if (loginPanel instanceof StackPane panel) {
                if (compact) {
                    if (!panel.getStyleClass().contains("compact")) panel.getStyleClass().add("compact");
                } else {
                    panel.getStyleClass().remove("compact");
                }
            }
        };
        widthProperty().addListener((observable, oldWidth, newWidth) -> adaptLayout.run());
        heightProperty().addListener((observable, oldHeight, newHeight) -> adaptLayout.run());
        adaptLayout.run();
    }

    // ------------------------------------------------------------ côté gauche
    private Node visual() {
        // marque en haut à gauche : pastille crème + « EmployGo »
        StackPane mark = new StackPane(Ui.icon("buses", 28, "#2B124C"));
        mark.getStyleClass().add("brand-mark");
        mark.setMinSize(57, 57);
        mark.setPrefSize(57, 57);
        mark.setMaxSize(57, 57);
        HBox brand = new HBox(18, mark, new VBox(2,
                Ui.label("EmploGo", "emp-go-title"),
                Ui.label("Gestion du transport du personnel", "emp-go-sub")));
        brand.setAlignment(Pos.CENTER_LEFT);

        // carte blanche avec le logo, alignée à droite
        HBox logoRow = new HBox(Ui.spacer(), logoCard());

        // texte d'accroche en bas
        VBox copy = new VBox(8,
                Ui.label("TRANSPORT D’ENTREPRISE, SIMPLEMENT.", "login-eyebrow"),
                Ui.label("Simplifiez le transport\nde vos équipes", "login-h1"),
                wrapped("Planifiez les trajets, affectez vos ressources et suivez les présences depuis un espace unique.", "login-p", 620));

        VBox root = new VBox(22, brand, logoRow, Ui.spacer2(), copy);
        root.getStyleClass().add("login-visual");
        root.setPadding(new Insets(40, 60, 60, 68));
        return root;
    }

    private Node logoCard() {
        StackPane card = new StackPane();
        card.getStyleClass().add("logo-card");
        card.setMinSize(CARD, CARD);
        card.setPrefSize(CARD, CARD);
        card.setMaxSize(CARD, CARD);

        URL url = LoginView.class.getResource("/images/emplogo.png");
        if (url != null) {
            // chargement en haute résolution + lissage, proportions conservées
            ImageView iv = new ImageView(new Image(url.toExternalForm(), 1000, 1000, true, true));
            iv.setPreserveRatio(true);
            iv.setSmooth(true);
            iv.setFitWidth(CARD - 16);
            iv.setFitHeight(CARD - 16);
            card.getChildren().add(iv);

            // coins arrondis de la carte
            Rectangle clip = new Rectangle(CARD, CARD);
            clip.setArcWidth(56);
            clip.setArcHeight(56);
            card.setClip(clip);
        } else { // repli si l'image est absente
            VBox fallback = new VBox(6, Ui.icon("buses", 70, "#2B124C"),
                    Ui.label("E-M-P-L-O-G-O", "logo-fallback"),
                    Ui.label("EmploGo", "emp-sub"),
                    Ui.label("Gestion du transport du personnel", "muted"));
            fallback.setAlignment(Pos.CENTER);
            card.getChildren().add(fallback);
        }
        return card;
    }

    private static Label wrapped(String text, String style, double maxWidth) {
        Label l = Ui.label(text, style);
        l.setWrapText(true);
        l.setMaxWidth(maxWidth);
        return l;
    }

    // ------------------------------------------------------------ côté droit : formulaire
    private Node panel(BiConsumer<String, String> onLogin) {
        error.getStyleClass().add("login-error");
        error.setAlignment(Pos.CENTER_LEFT);
        error.setVisible(false);
        error.setManaged(false);

        TextField user = new TextField();
        user.setPromptText("Votre identifiant");

        PasswordField pass = new PasswordField();
        pass.setPromptText("Votre mot de passe");
        pass.getStyleClass().add("bare");
        TextField passVisible = new TextField();
        passVisible.getStyleClass().add("bare");
        passVisible.textProperty().bindBidirectional(pass.textProperty());
        passVisible.setVisible(false);
        passVisible.setManaged(false);
        StackPane stack = new StackPane(pass, passVisible);
        HBox.setHgrow(stack, Priority.ALWAYS);

        Button toggle = new Button("Afficher");
        toggle.getStyleClass().add("link-btn");
        toggle.setOnAction(e -> {
            boolean show = !passVisible.isVisible();
            passVisible.setVisible(show);
            passVisible.setManaged(show);
            pass.setVisible(!show);
            pass.setManaged(!show);
            toggle.setText(show ? "Masquer" : "Afficher");
        });
        HBox passRow = new HBox(6, stack, toggle);
        passRow.setAlignment(Pos.CENTER_LEFT);
        passRow.getStyleClass().add("password-row");

        Runnable submit = () -> {
            error.setVisible(false);
            error.setManaged(false);
            onLogin.accept(user.getText().trim(), pass.getText());
        };
        Button login = Ui.button("Se connecter", "primary", null, submit);
        login.setMaxWidth(Double.MAX_VALUE);
        user.setOnAction(e -> submit.run());
        pass.setOnAction(e -> submit.run());

        VBox form = new VBox(16,
                Ui.label("ESPACE SÉCURISÉ", "eyebrow"),
                Ui.label("Bienvenue", "login-h2"),
                wrapped("Connectez-vous pour accéder à votre espace de gestion.", "login-sub", 476),
                error,
                Ui.field("Identifiant", user),
                Ui.field("Mot de passe", passRow),
                login,
                wrapped("Utilisez les identifiants créés par l’administrateur.", "login-hint", 476));
        form.getStyleClass().add("login-form");
        form.setMinWidth(476);
        form.setPrefWidth(476);
        form.setMaxWidth(476);
        form.setMaxHeight(Region.USE_PREF_SIZE);

        StackPane wrap = new StackPane(form);
        wrap.getStyleClass().add("login-side");
        return wrap;
    }

    public void showError(String message) {
        if (error.getChildren().size() > 1 && error.getChildren().get(1) instanceof Label label) {
            label.setText(message);
        }
        error.setVisible(true);
        error.setManaged(true);
    }
}
