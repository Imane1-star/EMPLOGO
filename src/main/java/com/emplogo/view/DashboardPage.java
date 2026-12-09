package com.emplogo.view;

import java.time.LocalDate;
import java.time.YearMonth;
import java.time.format.DateTimeFormatter;
import java.util.Comparator;
import java.util.List;
import java.util.Locale;
import java.util.stream.Collectors;

import com.emplogo.Ctx;
import com.emplogo.Page;
import com.emplogo.controller.MainController;
import com.emplogo.model.Affectation;
import com.emplogo.model.Bus;
import com.emplogo.model.Employe;
import com.emplogo.model.Incident;
import com.emplogo.model.Inscription;
import com.emplogo.model.enums.StatutBus;
import com.emplogo.model.enums.StatutTrajet;

import javafx.geometry.Insets;
import javafx.geometry.Pos;
import javafx.scene.Group;
import javafx.scene.Node;
import javafx.scene.layout.ColumnConstraints;
import javafx.scene.layout.GridPane;
import javafx.scene.layout.HBox;
import javafx.scene.layout.Region;
import javafx.scene.layout.StackPane;
import javafx.scene.layout.VBox;
import javafx.scene.control.ButtonType;
import javafx.scene.control.Dialog;
import javafx.scene.control.Label;
import javafx.scene.control.ListView;
import javafx.scene.paint.Color;
import javafx.scene.shape.Arc;
import javafx.scene.shape.ArcType;
import javafx.scene.shape.Circle;

public final class DashboardPage {
    private static final DateTimeFormatter DATE_FORMAT = DateTimeFormatter.ofPattern("dd/MM");
    private static final DateTimeFormatter TIME_FORMAT = DateTimeFormatter.ofPattern("HH:mm");
    private static final DateTimeFormatter FULL_DATE_FORMAT =
            DateTimeFormatter.ofPattern("dd MMMM yyyy", Locale.FRENCH);

    private DashboardPage() {}

    public static Node build(Ctx ctx, MainController controller) {
        List<Employe> employees = controller.chargerEmployes();
        List<Bus> buses = controller.chargerBus();
        List<Affectation> assignments = controller.rechercherAffectations("");
        List<Incident> incidents = controller.rechercherIncidents("");
        LocalDate today = LocalDate.now();

        List<Affectation> activeAssignments = assignments.stream()
                .filter(a -> !"ANNULEE".equals(a.getStatut()))
                .collect(Collectors.toList());
        List<Affectation> todayAssignments = activeAssignments.stream()
                .filter(a -> today.equals(a.getDateTrajet()))
                .collect(Collectors.toList());
        long activeEmployees = employees.stream().filter(Employe::isActif).count();
        long availableBuses = buses.stream().filter(b -> b.getStatut() == StatutBus.DISPONIBLE).count();
        long unavailableBuses = buses.size() - availableBuses;
        long monthlyIncidents = incidents.stream()
                .filter(i -> i.getDateHeure() != null
                        && YearMonth.from(i.getDateHeure()).equals(YearMonth.from(today)))
                .count();

        // --- actions rapides
        HBox quick = new HBox(8, Ui.spacer(),
                Ui.button("Nouveau trajet", "primary", "plus", () -> AffectationDialog.showAdd(controller)
                        .filter(controller::ajouterAffectation).ifPresent(a -> ctx.navigate(Page.TRIPS))),
                Ui.button("Nouvel employé", "secondary", "plus", () -> EmployeDialog.showAdd()
                        .filter(controller::ajouterEmploye).ifPresent(e -> ctx.navigate(Page.EMPLOYEES))),
                Ui.button("Enregistrer un incident", "soft", null,
                        () -> IncidentDialog.showAdd(controller, ctx.isDriver())
                                .filter(controller::ajouterIncident).ifPresent(i -> ctx.navigate(Page.INCIDENTS))));

        // --- points d'attention calculés depuis les données
        long emptyTrips = todayAssignments.stream().filter(a -> a.getInscrits() == 0).count();
        long nearlyFullTrips = todayAssignments.stream()
                .filter(a -> a.getCapacite() > 0 && a.getInscrits() >= a.getCapacite() * 0.8)
                .count();
        HBox alert = new HBox(22,
                Ui.label("Points d’attention", "alert-title"),
                chip(String.valueOf(unavailableBuses), " bus indisponible(s)"),
                chip(String.valueOf(emptyTrips), " trajet(s) sans inscription"),
                chip(String.valueOf(nearlyFullTrips), " trajet(s) presque complets"));
        alert.getStyleClass().add("alert-strip");
        alert.setAlignment(Pos.CENTER_LEFT);

        // --- cartes statistiques
        String[][] stats = {
            {"Trajets aujourd’hui", String.valueOf(todayAssignments.size()), today.format(FULL_DATE_FORMAT), "trips", "TRIPS"},
            {"Employés actifs", String.valueOf(activeEmployees), employees.size() + " au total", "employees", "EMPLOYEES"},
            {"Bus disponibles", availableBuses + " / " + buses.size(),
                    unavailableBuses + " indisponible(s)", "buses", "BUSES"},
            {"Incidents du mois", String.valueOf(monthlyIncidents), YearMonth.from(today).format(
                    DateTimeFormatter.ofPattern("MMMM yyyy", Locale.FRENCH)), "incidents", "INCIDENTS"},
        };
        GridPane statGrid = grid(25, 25, 25, 25);
        for (int i = 0; i < stats.length; i++) {
            final Page target = Page.valueOf(stats[i][4]);
            statGrid.add(Ui.statCard(stats[i][0], stats[i][1], stats[i][2], stats[i][3],
                    () -> ctx.navigate(target)), i, 0);
        }

        // --- graphiques fondés sur l'historique réel
        VBox lineCard = Ui.card(
                Ui.cardTitle("Nombre de trajets par semaine", "6 dernières semaines", null, null),
                weeklyTripsChart(activeAssignments, today));
        VBox donutCard = Ui.card(
                Ui.cardTitle("Disponibilité du parc", "État actuel des bus", null, null),
                donut(availableBuses, buses.size()),
                legend(availableBuses, unavailableBuses));
        VBox barCard = Ui.card(
                Ui.cardTitle("Trajets par mois", "6 derniers mois", null, null),
                monthlyTripsChart(activeAssignments, today));
        for (VBox c : new VBox[]{lineCard, donutCard, barCard}) {
            c.getStyleClass().add("chart-card");
            Ui.fixHeight(c, 250);
        }
        GridPane charts = grid(41, 24, 35);
        charts.add(lineCard, 0, 0);
        charts.add(donutCard, 1, 0);
        charts.add(barCard, 2, 0);

        // --- trajets du jour + derniers incidents
        List<Affectation> displayedTrips = todayAssignments.stream()
                .sorted(Comparator.comparing(Affectation::getHeureDepart,
                        Comparator.nullsLast(Comparator.naturalOrder())))
                .limit(5)
                .collect(Collectors.toList());
        String[][] rows = new String[displayedTrips.size()][];
        for (int i = 0; i < displayedTrips.size(); i++) {
            Affectation trip = displayedTrips.get(i);
            rows[i] = new String[]{
                trip.getHeureDepart() == null ? "" : trip.getHeureDepart().format(TIME_FORMAT),
                trip.getLieuArrivee(),
                trip.getImmatriculation(),
                trip.getChauffeurNom(),
                trip.getInscrits() + " / " + trip.getCapacite(),
                StatutTrajet.libelleOf(trip.getStatut()),
                String.valueOf(trip.getIdAffectation())
            };
        }
        VBox tripsCard = Ui.card(
                Ui.cardTitle("Trajets du jour", today.format(FULL_DATE_FORMAT), "Voir tous",
                        () -> ctx.navigate(Page.TRIPS)),
                Ui.table(new String[]{"Heure", "Destination", "Bus", "Chauffeur", "Occupation", "Statut"},
                        rows, 5, "Voir passagers", row -> showPassengers(controller, row)));
        VBox incidentsCard = Ui.card(
                Ui.cardTitle("Derniers incidents", "Mise à jour à l’ouverture du tableau de bord", null, null),
                incidentList(ctx, incidents));
        GridPane bottom = grid(66.6, 33.4);
        bottom.add(tripsCard, 0, 0);
        bottom.add(incidentsCard, 1, 0);
        for (VBox c : new VBox[]{tripsCard, incidentsCard}) {
            c.setPadding(new Insets(15));
        }

        return Ui.page(quick, alert, statGrid, charts, bottom);
    }

    private static void showPassengers(MainController controller, String[] row) {
        if (row == null || row.length < 7) return;
        int idAffectation;
        try {
            idAffectation = Integer.parseInt(row[6]);
        } catch (NumberFormatException ignored) {
            return;
        }
        List<Inscription> passengers = controller.passagers(idAffectation);
        Dialog<Void> dialog = new Dialog<>();
        dialog.setTitle("Passagers — Trajet T" + idAffectation);
        dialog.getDialogPane().getButtonTypes().add(ButtonType.CLOSE);
        ListView<String> list = new ListView<>();
        for (Inscription inscription : passengers) {
            String name = inscription.getEmploye() == null
                    ? "Employé" : inscription.getEmploye().getNomComplet();
            String presence = inscription.getStatutPresence() == null
                    ? "Non renseigné" : inscription.getStatutPresence().libelle();
            list.getItems().add(name + " — " + presence);
        }
        list.setPlaceholder(new Label("Aucun passager inscrit pour ce trajet."));
        list.setPrefSize(460, 320);
        dialog.getDialogPane().setContent(list);
        dialog.showAndWait();
    }

    private static GridPane grid(double... percents) {
        GridPane g = new GridPane();
        g.setHgap(12);
        for (double p : percents) {
            ColumnConstraints c = new ColumnConstraints();
            c.setPercentWidth(p);
            g.getColumnConstraints().add(c);
        }
        return g;
    }

    private static HBox chip(String number, String text) {
        HBox h = new HBox(Ui.label(number, "alert-num"), Ui.label(text, "alert-text"));
        h.setAlignment(Pos.CENTER_LEFT);
        return h;
    }

    private static Node weeklyTripsChart(List<Affectation> assignments, LocalDate today) {
        LocalDate firstWeek = today.minusWeeks(5);
        String[] labels = new String[6];
        double[] values = new double[6];
        for (int i = 0; i < labels.length; i++) {
            LocalDate start = firstWeek.plusWeeks(i);
            LocalDate end = start.plusWeeks(1);
            labels[i] = start.format(DATE_FORMAT);
            values[i] = assignments.stream()
                    .filter(a -> a.getDateTrajet() != null
                            && !a.getDateTrajet().isBefore(start)
                            && a.getDateTrajet().isBefore(end)
                            && !a.getDateTrajet().isAfter(today))
                    .count();
        }
        return Ui.areaChart(labels, values);
    }

    private static Node monthlyTripsChart(List<Affectation> assignments, LocalDate today) {
        YearMonth currentMonth = YearMonth.from(today);
        String[] labels = new String[6];
        double[] values = new double[6];
        DateTimeFormatter monthFormat = DateTimeFormatter.ofPattern("MMM", Locale.FRENCH);
        for (int i = 0; i < labels.length; i++) {
            YearMonth month = currentMonth.minusMonths(labels.length - i - 1);
            labels[i] = month.format(monthFormat);
            values[i] = assignments.stream()
                    .filter(a -> a.getDateTrajet() != null && YearMonth.from(a.getDateTrajet()).equals(month))
                    .count();
        }
        return Ui.barChart(labels, values);
    }

    private static Node donut(long available, long total) {
        double ratio = total == 0 ? 0 : (double) available / total;
        double percent = ratio * 100;
        Circle base = new Circle(52, Color.web("#DFB6B2"));
        Arc arc = new Arc(0, 0, 52, 52, 90, -360 * ratio);
        arc.setType(ArcType.ROUND);
        arc.setFill(Color.web("#16A34A"));
        Circle hole = new Circle(36, Color.WHITE);
        String value = total == 0 ? "—" : String.format(Locale.FRANCE, "%.0f%%", percent);
        VBox text = new VBox(Ui.label(value, "donut-value"), Ui.label("Disponibles", "donut-sub"));
        text.setAlignment(Pos.CENTER);
        text.setMaxSize(Region.USE_PREF_SIZE, Region.USE_PREF_SIZE);
        StackPane s = new StackPane(new Group(base, arc, hole), text);
        s.setPadding(new Insets(4, 0, 8, 0));
        return s;
    }

    private static Node legend(long available, long unavailable) {
        HBox h = new HBox(16,
                legendItem("#16A34A", "Disponibles " + available),
                legendItem("#DFB6B2", "Indisponibles " + unavailable));
        h.setAlignment(Pos.CENTER);
        return h;
    }

    private static Node legendItem(String color, String text) {
        HBox h = new HBox(6, new Circle(4, Color.web(color)), Ui.label(text, "muted"));
        h.setAlignment(Pos.CENTER_LEFT);
        return h;
    }

    private static Node incidentList(Ctx ctx, List<Incident> incidents) {
        List<Incident> latest = incidents.stream().limit(3).collect(Collectors.toList());
        VBox list = new VBox(8);
        for (Incident incident : latest) {
            String date = incident.getDateHeure() == null ? ""
                    : incident.getDateHeure().format(DateTimeFormatter.ofPattern("dd/MM/yyyy HH:mm"));
            String type = incident.getType() == null ? "Incident" : incident.getType().name();
            HBox row = new HBox(10, Ui.badge(type),
                    new VBox(2, Ui.label(incident.getDescription(), "incident-title"),
                            Ui.label(incident.getNomLigne() + " • " + date, "muted")),
                    Ui.spacer(), Ui.label("›", "chevron"));
            row.setAlignment(Pos.CENTER_LEFT);
            row.getStyleClass().add("incident-row");
            row.setOnMouseClicked(e -> ctx.navigate(Page.INCIDENTS));
            list.getChildren().add(row);
        }
        if (latest.isEmpty()) {
            list.getChildren().add(Ui.label("Aucun incident enregistré.", "muted"));
        }
        return list;
    }
}
