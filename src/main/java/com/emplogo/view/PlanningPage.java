package com.emplogo.view;

import com.emplogo.Ctx;
import com.emplogo.Page;
import com.emplogo.controller.MainController;
import com.emplogo.model.Inscription;
import com.emplogo.model.Trajet;

import javafx.geometry.Pos;
import javafx.scene.Node;
import javafx.scene.control.ButtonType;
import javafx.scene.control.Dialog;
import javafx.scene.control.Label;
import javafx.scene.control.ListView;
import javafx.scene.layout.HBox;
import javafx.scene.layout.VBox;

import java.time.format.DateTimeFormatter;
import java.util.List;

/** « Mon planning » : vue du chauffeur, alimentée par les affectations de la base. */
public final class PlanningPage {
    private static final DateTimeFormatter DATE = DateTimeFormatter.ofPattern("dd/MM/yyyy");
    private static final DateTimeFormatter TIME = DateTimeFormatter.ofPattern("HH:mm");

    private PlanningPage() {}

    public static Node build(Ctx ctx, MainController controller) {
        Integer chauffeurId = controller.idChauffeurConnecte();
        VBox content = new VBox(16);
        HBox hero = new HBox(
                new VBox(4,
                        Ui.label("Espace chauffeur", "hero-small"),
                        Ui.label("Mon planning", "hero-h2"),
                        Ui.label("Consultez vos trajets et les passagers inscrits.", "hero-small")),
                Ui.spacer(),
                Ui.button("Signaler un incident", "soft", null, () ->
                        IncidentDialog.showAdd(controller, true)
                                .filter(controller::ajouterIncident)
                                .ifPresent(i -> ctx.navigate(Page.INCIDENTS))));
        hero.setAlignment(Pos.CENTER_LEFT);
        hero.getStyleClass().add("driver-hero");
        content.getChildren().add(hero);

        if (chauffeurId == null) {
            content.getChildren().add(Ui.card(
                    Ui.label("Votre compte n'est pas associé à un chauffeur.", "card-h3"),
                    Ui.label("Demandez à l'administrateur de lier ce compte à l'employé correspondant dans la gestion des comptes.",
                            "muted")));
            return Ui.page(content);
        }

        List<Trajet> trips = controller.planningChauffeur(chauffeurId);
        if (trips.isEmpty()) {
            content.getChildren().add(Ui.card(Ui.label("Aucun trajet programmé pour votre compte.", "muted")));
        } else {
            for (Trajet trip : trips) content.getChildren().add(routeCard(controller, trip));
        }
        return Ui.page(content);
    }

    private static VBox routeCard(MainController controller, Trajet trip) {
        String date = trip.getDate() == null ? "" : trip.getDate().format(DATE);
        String departure = trip.getHeureDepart() == null ? "" : trip.getHeureDepart().format(TIME);
        String arrival = trip.getHeureArrivee() == null ? "" : trip.getHeureArrivee().format(TIME);
        String bus = trip.getBus() == null ? "Bus non renseigné" : trip.getBus().getImmatriculation();
        String routeName = trip.getNomLigne() == null ? "Trajet" : trip.getNomLigne();
        String status = trip.getStatut() == null ? "" : trip.getStatut().libelle();
        List<Inscription> passengers = controller.passagers(trip.getIdTrajet());

        HBox top = new HBox(
                new VBox(3, Ui.label(routeName, "card-h3"),
                        Ui.label(date + " • " + departure + " – " + arrival, "muted")),
                Ui.spacer(), Ui.badge(status));
        top.setAlignment(Pos.TOP_LEFT);

        VBox details = new VBox(5,
                Ui.label("Arrivée : " + (trip.getDestination() == null ? "—" : trip.getDestination()), "cell-text"),
                Ui.label("Bus : " + bus, "muted"),
                Ui.label(passengers.size() + " passager(s) inscrit(s)", "muted"));

        VBox card = Ui.card(top, details,
                Ui.button("Voir la liste des passagers", "secondary", null,
                        () -> showPassengers(controller, trip)));
        card.setSpacing(14);
        card.getStyleClass().add("route-card");
        return card;
    }

    private static void showPassengers(MainController controller, Trajet trip) {
        List<Inscription> passengers = controller.passagers(trip.getIdTrajet());
        Dialog<Void> dialog = new Dialog<>();
        dialog.setTitle("Passagers — " + (trip.getNomLigne() == null ? "Trajet" : trip.getNomLigne()));
        dialog.getDialogPane().getButtonTypes().add(ButtonType.CLOSE);
        ListView<String> list = new ListView<>();
        for (Inscription inscription : passengers) {
            String name = inscription.getEmploye() == null ? "Employé" : inscription.getEmploye().getNomComplet();
            String presence = inscription.getStatutPresence() == null
                    ? "Non renseigné" : inscription.getStatutPresence().libelle();
            list.getItems().add(name + " — " + presence);
        }
        list.setPlaceholder(new Label("Aucun passager inscrit pour ce trajet."));
        list.setPrefSize(460, 320);
        dialog.getDialogPane().setContent(list);
        dialog.showAndWait();
    }
}
