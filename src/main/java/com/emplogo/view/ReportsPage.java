package com.emplogo.view;

import javafx.geometry.Insets;
import javafx.geometry.Pos;
import javafx.scene.Node;
import javafx.scene.control.DatePicker;
import javafx.scene.control.Label;
import javafx.scene.control.ToggleButton;
import javafx.scene.control.ToggleGroup;
import javafx.scene.layout.ColumnConstraints;
import javafx.scene.layout.GridPane;
import javafx.scene.layout.HBox;
import javafx.scene.layout.VBox;
import javafx.stage.FileChooser;
import javafx.stage.Window;

import java.io.File;
import java.io.IOException;
import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.time.temporal.ChronoUnit;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

import com.emplogo.Ctx;
import com.emplogo.controller.MainController;
import com.emplogo.model.Affectation;
import com.emplogo.model.Bus;
import com.emplogo.model.Incident;
import com.emplogo.model.Inscription;
import com.emplogo.model.Rapport;
import com.emplogo.model.Trajet;
import com.emplogo.model.enums.StatutPresence;
import com.emplogo.model.enums.StatutTrajet;

public final class ReportsPage {
    private static final DateTimeFormatter DATE_FORMAT = DateTimeFormatter.ofPattern("dd/MM/yyyy");
    private static final DateTimeFormatter DAY_FORMAT = DateTimeFormatter.ofPattern("dd/MM");
    private static final DateTimeFormatter MONTH_FORMAT = DateTimeFormatter.ofPattern("MMM yyyy", Locale.FRENCH);

    private ReportsPage() {}

    public static Node build(Ctx ctx, MainController controller) {
        List<Affectation> affectations = controller.rechercherAffectations("");
        List<Inscription> inscriptions = controller.rechercherInscriptions("");
        List<Incident> incidents = controller.rechercherIncidents("");

        LocalDate today = LocalDate.now();
        DatePicker fromDate = new DatePicker(today.minusDays(29));
        DatePicker toDate = new DatePicker(today);

        ToggleGroup periodGroup = new ToggleGroup();
        ToggleButton b7 = period("7 jours", periodGroup);
        ToggleButton b30 = period("30 jours", periodGroup);
        ToggleButton bQuarter = period("Trimestre", periodGroup);
        b30.setSelected(true);

        GridPane stats = grid(25, 25, 25, 25);
        GridPane charts = grid(50, 50);
        Label rangeMessage = Ui.label("", "muted");

        VBox filterCard = Ui.card();
        HBox left = new HBox(10,
                Ui.field("Du", fromDate),
                Ui.field("Au", toDate),
                new HBox(-1, b7, b30, bQuarter));
        left.setAlignment(Pos.BOTTOM_LEFT);
        HBox exportButtons = new HBox(8,
                Ui.button("Exporter CSV", "secondary", null,
                        () -> exportReport(ctx, filterCard, "csv", fromDate.getValue(), toDate.getValue(),
                                affectations, inscriptions, incidents)),
                Ui.button("Exporter PDF", "primary", null,
                        () -> exportReport(ctx, filterCard, "pdf", fromDate.getValue(), toDate.getValue(),
                                affectations, inscriptions, incidents)));
        HBox filter = new HBox(left, Ui.spacer(), exportButtons);
        filter.setAlignment(Pos.CENTER_LEFT);
        filterCard.getChildren().addAll(filter, rangeMessage);
        filterCard.setPadding(new Insets(14));

        boolean[] updatingPeriod = {false};
        Runnable refresh = () -> render(fromDate.getValue(), toDate.getValue(),
                affectations, inscriptions, incidents, stats, charts, rangeMessage);

        b7.setOnAction(e -> setPeriod(fromDate, toDate, LocalDate.now().minusDays(6),
                LocalDate.now(), updatingPeriod, refresh));
        b30.setOnAction(e -> setPeriod(fromDate, toDate, LocalDate.now().minusDays(29),
                LocalDate.now(), updatingPeriod, refresh));
        bQuarter.setOnAction(e -> setPeriod(fromDate, toDate, LocalDate.now().minusMonths(3),
                LocalDate.now(), updatingPeriod, refresh));
        fromDate.valueProperty().addListener((obs, oldValue, newValue) -> {
            if (!updatingPeriod[0]) {
                periodGroup.selectToggle(null);
                refresh.run();
            }
        });
        toDate.valueProperty().addListener((obs, oldValue, newValue) -> {
            if (!updatingPeriod[0]) {
                periodGroup.selectToggle(null);
                refresh.run();
            }
        });

        refresh.run();
        return Ui.page(filterCard, stats, charts);
    }

    private static void setPeriod(DatePicker fromDate, DatePicker toDate, LocalDate from, LocalDate to,
                                  boolean[] updatingPeriod, Runnable refresh) {
        updatingPeriod[0] = true;
        try {
            fromDate.setValue(from);
            toDate.setValue(to);
        } finally {
            updatingPeriod[0] = false;
        }
        refresh.run();
    }

    private static void exportReport(Ctx ctx, Node owner, String format, LocalDate from, LocalDate to,
                                     List<Affectation> affectations, List<Inscription> inscriptions,
                                     List<Incident> incidents) {
        if (from == null || to == null || from.isAfter(to)) {
            ctx.error("Sélectionnez une période valide avant l’export.");
            return;
        }

        List<Affectation> selectedTrips = affectations.stream()
                .filter(a -> inPeriod(a.getDateTrajet(), from, to))
                .filter(a -> !"ANNULEE".equals(a.getStatut()))
                .toList();
        List<Trajet> reportTrips = selectedTrips.stream().map(affectation -> {
            Trajet trip = new Trajet(affectation.getIdAffectation(), affectation.getDateTrajet(),
                    affectation.getHeureDepart(), affectation.getLieuArrivee(),
                    StatutTrajet.fromCode(affectation.getStatut()));
            trip.setNomLigne(affectation.getNomLigne());
            trip.setHeureArrivee(affectation.getHeureArrivee());
            Bus bus = new Bus();
            bus.setCapacite(affectation.getCapacite());
            trip.setBus(bus);
            trip.setInscriptions(inscriptions.stream()
                    .filter(i -> "CONFIRMEE".equals(i.getStatut()))
                    .filter(i -> i.getTrajet() != null
                            && i.getTrajet().getIdTrajet() == affectation.getIdAffectation())
                    .toList());
            return trip;
        }).toList();
        List<Incident> reportIncidents = incidents.stream()
                .filter(i -> i.getDateHeure() != null && inPeriod(i.getDateHeure().toLocalDate(), from, to))
                .toList();
        Rapport report = new Rapport(0, from, to, "Statistiques transport", reportTrips, reportIncidents);

        Window window = owner.getScene() == null ? null : owner.getScene().getWindow();
        if (window == null) {
            ctx.error("Impossible d’ouvrir la fenêtre de sélection du fichier.");
            return;
        }

        String extension = format.toLowerCase(Locale.ROOT);
        FileChooser chooser = new FileChooser();
        chooser.setTitle("Exporter le rapport " + extension.toUpperCase(Locale.ROOT));
        chooser.getExtensionFilters().add(new FileChooser.ExtensionFilter(
                extension.toUpperCase(Locale.ROOT) + " (*." + extension + ")", "*." + extension));
        chooser.setInitialFileName("rapport_" + from.format(DateTimeFormatter.BASIC_ISO_DATE)
                + "_" + to.format(DateTimeFormatter.BASIC_ISO_DATE) + "." + extension);
        File destination = chooser.showSaveDialog(window);
        if (destination == null) return;

        try {
            File exported = report.exporter(extension, destination);
            ctx.toast("Rapport exporté : " + exported.getAbsolutePath());
        } catch (IOException e) {
            ctx.error("Échec de l’export du rapport : " + e.getMessage());
        }
    }

    private static void render(LocalDate from, LocalDate to,
                               List<Affectation> affectations, List<Inscription> inscriptions,
                               List<Incident> incidents, GridPane stats, GridPane charts, Label rangeMessage) {
        stats.getChildren().clear();
        charts.getChildren().clear();
        if (from == null || to == null || from.isAfter(to)) {
            rangeMessage.setText("La période sélectionnée est invalide.");
            addStats(stats, "—", "—", "—", "—",
                    "Sélectionnez une période valide", "Sélectionnez une période valide",
                    "Sélectionnez une période valide", "Sélectionnez une période valide");
            addCharts(charts, List.of(), List.of(), List.of());
            return;
        }

        rangeMessage.setText("Période : " + from.format(DATE_FORMAT) + " – " + to.format(DATE_FORMAT));
        List<Affectation> trips = affectations.stream()
                .filter(a -> inPeriod(a.getDateTrajet(), from, to))
                .filter(a -> !"ANNULEE".equals(a.getStatut()))
                .toList();
        List<Inscription> periodInscriptions = inscriptions.stream()
                .filter(i -> "CONFIRMEE".equals(i.getStatut()))
                .filter(i -> i.getTrajet() != null && inPeriod(i.getTrajet().getDate(), from, to))
                .toList();
        List<Incident> periodIncidents = incidents.stream()
                .filter(i -> i.getDateHeure() != null && inPeriod(i.getDateHeure().toLocalDate(), from, to))
                .toList();

        long attended = periodInscriptions.stream()
                .filter(i -> i.getStatutPresence() == StatutPresence.PRESENT
                        || i.getStatutPresence() == StatutPresence.RETARD)
                .count();
        long recorded = periodInscriptions.stream()
                .filter(i -> i.getStatutPresence() != null
                        && i.getStatutPresence() != StatutPresence.NON_RENSEIGNE)
                .count();
        long occupiedSeats = trips.stream().mapToLong(Affectation::getInscrits).sum();
        long availableSeats = trips.stream().mapToLong(Affectation::getCapacite).sum();

        addStats(stats,
                String.valueOf(trips.size()),
                percentage(attended, recorded),
                percentage(occupiedSeats, availableSeats),
                String.valueOf(periodIncidents.size()),
                "Trajets non annulés",
                recorded == 0 ? "Aucune présence enregistrée" : attended + " présence(s) sur " + recorded + " pointage(s)",
                occupiedSeats + " inscrit(s) sur " + availableSeats + " place(s)",
                "Incidents sur la période");

        List<Bucket> buckets = buckets(from, to);
        addCharts(charts, buckets, trips, periodIncidents);
    }

    private static void addStats(GridPane stats, String trips, String attendance, String occupancy, String incidents,
                                 String tripsDetails, String attendanceDetails, String occupancyDetails,
                                 String incidentsDetails) {
        stats.add(Ui.statCard("Nombre de trajets", trips, tripsDetails, null, null), 0, 0);
        stats.add(Ui.statCard("Taux de présence", attendance, attendanceDetails, null, null), 1, 0);
        stats.add(Ui.statCard("Taux de remplissage", occupancy, occupancyDetails, null, null), 2, 0);
        stats.add(Ui.statCard("Nombre d’incidents", incidents, incidentsDetails, null, null), 3, 0);
    }

    private static void addCharts(GridPane charts, List<Bucket> buckets,
                                  List<Affectation> trips, List<Incident> incidents) {
        String[] labels = buckets.stream().map(Bucket::label).toArray(String[]::new);
        double[] tripCounts = buckets.stream()
                .mapToDouble(bucket -> trips.stream()
                        .filter(a -> inPeriod(a.getDateTrajet(), bucket.start(), bucket.end()))
                        .count())
                .toArray();
        double[] incidentCounts = buckets.stream()
                .mapToDouble(bucket -> incidents.stream()
                        .filter(i -> i.getDateHeure() != null
                                && inPeriod(i.getDateHeure().toLocalDate(), bucket.start(), bucket.end()))
                        .count())
                .toArray();

        VBox tripCard = chartCard("Trajets par période", "Trajets non annulés",
                Ui.barChart(labels, tripCounts));
        VBox incidentCard = chartCard("Incidents par période", "Incidents enregistrés",
                Ui.areaChart(labels, incidentCounts));
        charts.add(tripCard, 0, 0);
        charts.add(incidentCard, 1, 0);
    }

    private static VBox chartCard(String title, String subtitle, Node chart) {
        VBox card = Ui.card(Ui.cardTitle(title, subtitle, null, null), chart);
        card.getStyleClass().add("chart-card");
        Ui.fixHeight(card, 270);
        return card;
    }

    private static List<Bucket> buckets(LocalDate from, LocalDate to) {
        long days = ChronoUnit.DAYS.between(from, to) + 1;
        List<Bucket> buckets = new ArrayList<>();
        if (days > 90) {
            for (LocalDate month = from.withDayOfMonth(1); !month.isAfter(to); month = month.plusMonths(1)) {
                LocalDate start = month.isBefore(from) ? from : month;
                LocalDate monthEnd = month.withDayOfMonth(month.lengthOfMonth());
                LocalDate end = monthEnd.isAfter(to) ? to : monthEnd;
                buckets.add(new Bucket(start, end, month.format(MONTH_FORMAT)));
            }
        } else {
            int step = days <= 14 ? 1 : 7;
            for (LocalDate start = from; !start.isAfter(to); start = start.plusDays(step)) {
                LocalDate end = start.plusDays(step - 1L);
                if (end.isAfter(to)) end = to;
                buckets.add(new Bucket(start, end, start.format(DAY_FORMAT)));
            }
        }
        return buckets;
    }

    private static String percentage(long numerator, long denominator) {
        return denominator == 0 ? "—"
                : String.format(Locale.FRANCE, "%.1f %%", numerator * 100.0 / denominator);
    }

    private static boolean inPeriod(LocalDate date, LocalDate from, LocalDate to) {
        return date != null && !date.isBefore(from) && !date.isAfter(to);
    }

    private static ToggleButton period(String text, ToggleGroup group) {
        ToggleButton button = new ToggleButton(text);
        button.setToggleGroup(group);
        button.getStyleClass().addAll("seg", "period");
        return button;
    }

    private static GridPane grid(double... percents) {
        GridPane grid = new GridPane();
        grid.setHgap(12);
        for (double percent : percents) {
            ColumnConstraints column = new ColumnConstraints();
            column.setPercentWidth(percent);
            grid.getColumnConstraints().add(column);
        }
        return grid;
    }

    private record Bucket(LocalDate start, LocalDate end, String label) {}
}
