package com.emplogo.view;

import com.emplogo.Ctx;
import com.emplogo.controller.MainController;
import com.emplogo.dao.Option;
import com.emplogo.model.Inscription;
import com.emplogo.model.enums.StatutPresence;

import javafx.geometry.Insets;
import javafx.geometry.Pos;
import javafx.scene.Node;
import javafx.scene.control.ComboBox;
import javafx.scene.control.Label;
import javafx.scene.layout.ColumnConstraints;
import javafx.scene.layout.GridPane;
import javafx.scene.layout.HBox;
import javafx.scene.layout.VBox;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

public final class AttendancePage {
    private AttendancePage() {}

    public static Node build(Ctx ctx, MainController controller) {
        List<Option> assignments = controller.trajetsOuverts(0);
        ComboBox<Option> assignment = new ComboBox<>();
        assignment.getItems().setAll(assignments);
        assignment.setMaxWidth(420);
        if (!assignments.isEmpty()) assignment.getSelectionModel().selectFirst();

        VBox list = new VBox();
        Label counter = Ui.label("Sélectionnez un trajet.", "muted");
        Map<Integer, ComboBox<StatutPresence>> choices = new LinkedHashMap<>();
        List<Inscription> inscriptions = new ArrayList<>();

        Runnable reload = () -> {
            list.getChildren().clear();
            choices.clear();
            inscriptions.clear();
            Option selected = assignment.getValue();
            if (selected == null) {
                list.getChildren().add(Ui.label("Aucun trajet disponible pour la saisie des présences.", "muted"));
                counter.setText("Aucune inscription à afficher");
                return;
            }

            list.getChildren().add(row(Ui.label("EMPLOYÉ", "th"),
                    Ui.label("MATRICULE", "th"), Ui.label("STATUT DE PRÉSENCE", "th"), "presence-head"));

            inscriptions.addAll(controller.passagers(selected.id()));
            for (Inscription inscription : inscriptions) {
                String name = inscription.getEmploye() == null ? "" : inscription.getEmploye().getNomComplet();
                String matricule = inscription.getEmploye() == null ? "" : inscription.getEmploye().getMatricule();

                ComboBox<StatutPresence> status = new ComboBox<>();
                status.getItems().setAll(StatutPresence.values());
                status.setMaxWidth(220);
                status.setValue(inscription.getStatutPresence() == null
                        ? StatutPresence.NON_RENSEIGNE : inscription.getStatutPresence());
                status.valueProperty().addListener((obs, oldStatus, newStatus) ->
                        reloadCounter(counter, inscriptions, choices));
                choices.put(inscription.getIdInscription(), status);

                list.getChildren().add(row(Ui.label(name == null ? "" : name, "person-name"),
                        Ui.label(matricule == null ? "" : matricule, "cell-text"),
                        status, "presence-row"));
            }
            counter.setText(inscriptions.size() + " passager(s) inscrit(s) • "
                    + choices.values().stream().filter(c -> c.getValue() != StatutPresence.NON_RENSEIGNE).count()
                    + " présence(s) renseignée(s)");
        };

        assignment.valueProperty().addListener((obs, oldValue, newValue) -> reload.run());
        reload.run();

        HBox filters = new HBox(10, Ui.field("Trajet programmé", assignment));
        filters.setAlignment(Pos.BOTTOM_LEFT);
        HBox top = new HBox(filters, Ui.spacer(),
                Ui.button("Tout marquer présent", "secondary", null, () -> {
                    choices.values().forEach(c -> c.setValue(StatutPresence.PRESENT));
                    reloadCounter(counter, inscriptions, choices);
                }));
        top.setAlignment(Pos.CENTER_LEFT);
        top.setPadding(new Insets(0, 0, 15, 0));

        HBox save = new HBox(counter, Ui.spacer(),
                Ui.button("Enregistrer les présences", "primary", null, () -> {
                    if (inscriptions.isEmpty()) {
                        ctx.error("Aucun passager inscrit pour ce trajet.");
                        return;
                    }
                    Map<Integer, StatutPresence> values = new LinkedHashMap<>();
                    choices.forEach((id, combo) -> values.put(id, combo.getValue()));
                    if (controller.enregistrerPresences(values)) {
                        inscriptions.forEach(i -> {
                            ComboBox<StatutPresence> combo = choices.get(i.getIdInscription());
                            if (combo != null && combo.getValue() != null) i.enregistrerPresence(combo.getValue());
                        });
                        reloadCounter(counter, inscriptions, choices);
                    }
                }));
        save.setAlignment(Pos.CENTER_LEFT);
        save.getStyleClass().add("save-bar");

        VBox card = Ui.card(top, list, save);
        card.getStyleClass().add("main-card");
        return Ui.page(card);
    }

    private static void reloadCounter(Label counter, List<Inscription> inscriptions,
                                      Map<Integer, ComboBox<StatutPresence>> choices) {
        long n = choices.values().stream()
                .filter(c -> c.getValue() != null && c.getValue() != StatutPresence.NON_RENSEIGNE).count();
        counter.setText(inscriptions.size() + " passager(s) inscrit(s) • " + n + " présence(s) renseignée(s)");
    }

    private static GridPane row(Node a, Node b, Node c, String styleClass) {
        GridPane g = new GridPane();
        g.getStyleClass().add(styleClass);
        double[] widths = {40, 25, 35};
        for (double width : widths) {
            ColumnConstraints column = new ColumnConstraints();
            column.setPercentWidth(width);
            g.getColumnConstraints().add(column);
        }
        g.add(a, 0, 0);
        g.add(b, 1, 0);
        g.add(c, 2, 0);
        GridPane.setValignment(a, javafx.geometry.VPos.CENTER);
        return g;
    }
}
