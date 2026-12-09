package com.emplogo.model;

import java.io.File;
import java.io.IOException;
import java.time.LocalDate;
import java.util.List;

import com.emplogo.model.enums.StatutPresence;

public class Rapport {

    private int idRapport;
    private LocalDate periodeDebut;
    private LocalDate periodeFin;
    private String type;
    private List<Trajet> trajets;
    private List<Incident> incidents = List.of();

    public Rapport() {
    }

    public Rapport(int idRapport, LocalDate periodeDebut, LocalDate periodeFin,
                   String type, List<Trajet> trajets) {
        this(idRapport, periodeDebut, periodeFin, type, trajets, List.of());
    }

    public Rapport(int idRapport, LocalDate periodeDebut, LocalDate periodeFin,
                   String type, List<Trajet> trajets, List<Incident> incidents) {
        this.idRapport = idRapport;
        this.periodeDebut = periodeDebut;
        this.periodeFin = periodeFin;
        this.type = type;
        this.trajets = trajets;
        setIncidents(incidents);
    }

    public int calculerNbTrajets() {
        return trajets == null ? 0 : trajets.size();
    }

    public double calculerTauxPresence() {
        long total = 0;
        long presents = 0;
        if (trajets != null) {
            for (Trajet trajet : trajets) {
                for (Inscription inscription : confirmedInscriptions(trajet)) {
                    StatutPresence status = inscription.getStatutPresence();
                    if (status != null && status != StatutPresence.NON_RENSEIGNE) {
                        total++;
                        if (status == StatutPresence.PRESENT || status == StatutPresence.RETARD) presents++;
                    }
                }
            }
        }
        return total == 0 ? 0.0 : presents * 100.0 / total;
    }

    public double calculerTauxRemplissage() {
        long places = 0;
        long inscrits = 0;
        if (trajets != null) {
            for (Trajet trajet : trajets) {
                inscrits += confirmedInscriptions(trajet).size();
                if (trajet.getBus() != null) places += trajet.getBus().getCapacite();
            }
        }
        return places == 0 ? 0.0 : inscrits * 100.0 / places;
    }

    public double estimerCouts() {
        // Exemple simplifié : 1.5 unité par trajet
        return calculerNbTrajets() * 1.5;
    }

    public File exporter(String format) throws IOException {
        return RapportExporter.export(this, format, null);
    }

    public File exporter(String format, File destination) throws IOException {
        if (destination == null) throw new IllegalArgumentException("Le fichier de destination est obligatoire.");
        return RapportExporter.export(this, format, destination);
    }

    private static List<Inscription> confirmedInscriptions(Trajet trajet) {
        if (trajet == null || trajet.getInscriptions() == null) return List.of();
        return trajet.getInscriptions().stream()
                .filter(inscription -> inscription != null && "CONFIRMEE".equals(inscription.getStatut()))
                .toList();
    }

    public int getIdRapport() { return idRapport; }
    public void setIdRapport(int idRapport) { this.idRapport = idRapport; }

    public LocalDate getPeriodeDebut() { return periodeDebut; }
    public void setPeriodeDebut(LocalDate periodeDebut) { this.periodeDebut = periodeDebut; }

    public LocalDate getPeriodeFin() { return periodeFin; }
    public void setPeriodeFin(LocalDate periodeFin) { this.periodeFin = periodeFin; }

    public String getType() { return type; }
    public void setType(String type) { this.type = type; }

    public List<Trajet> getTrajets() { return trajets; }
    public void setTrajets(List<Trajet> trajets) { this.trajets = trajets; }

    public List<Incident> getIncidents() { return incidents; }
    public void setIncidents(List<Incident> incidents) {
        this.incidents = incidents == null ? List.of() : List.copyOf(incidents);
    }
}
