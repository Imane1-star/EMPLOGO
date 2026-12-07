package com.emplogo.model;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.File;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.util.ArrayList;
import java.util.List;

import org.apache.pdfbox.Loader;
import org.apache.pdfbox.pdmodel.PDDocument;
import org.apache.pdfbox.text.PDFTextStripper;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import com.emplogo.model.enums.StatutPresence;
import com.emplogo.model.enums.StatutTrajet;
import com.emplogo.model.enums.TypeIncident;

class RapportExportTest {

    @TempDir
    Path tempDirectory;

    @Test
    void exporterCsv_ecritLaSyntheseEtLesDonneesAvecEchappement() throws Exception {
        Rapport report = report();
        File requested = tempDirectory.resolve("rapport.txt").toFile();

        File exported = report.exporter("CSV", requested);

        assertEquals("rapport.csv", exported.getName());
        String content = Files.readString(exported.toPath(), StandardCharsets.UTF_8);
        assertTrue(content.contains("\"SYNTHÈSE\""));
        assertTrue(content.contains("\"TRAJETS\""));
        assertTrue(content.contains("\"INCIDENTS\""));
        assertTrue(content.contains("\"Taux de présence (%)\",\"50.0\""));
        assertTrue(content.contains("\"Ligne, spéciale\""));
        assertTrue(content.contains("\"Description avec \"\"guillemets\"\"\""));
    }

    @Test
    void exporterPdf_produitUnPdfLisible() throws Exception {
        File exported = report().exporter("pdf", tempDirectory.resolve("rapport.pdf").toFile());

        try (PDDocument document = Loader.loadPDF(exported)) {
            String content = new PDFTextStripper().getText(document);
            assertTrue(content.contains("Statistiques transport"));
            assertTrue(content.contains("Ligne, spéciale"), content);
            assertTrue(content.contains("INCIDENTS"));
        }
    }

    @Test
    void exporterPdf_creePlusieursPagesPourUnRapportLong() throws Exception {
        List<Incident> incidents = new ArrayList<>();
        for (int i = 1; i <= 60; i++) {
            incidents.add(new Incident(i, TypeIncident.AUTRE, "Description incident " + i,
                    LocalDateTime.of(2026, 12, 1, 9, 15)));
        }
        Rapport report = new Rapport(2, LocalDate.of(2026, 12, 1), LocalDate.of(2026, 12, 1),
                "Rapport long", List.of(), incidents);

        File exported = report.exporter("pdf", tempDirectory.resolve("rapport-long.pdf").toFile());

        try (PDDocument document = Loader.loadPDF(exported)) {
            assertTrue(document.getNumberOfPages() > 1);
            String content = new PDFTextStripper().getText(document);
            assertTrue(content.contains("INCIDENTS (suite)"));
            assertTrue(content.contains("Description incident 60"));
        }
    }

    @Test
    void exporter_refuseLesFormatsNonSupportes() {
        File target = tempDirectory.resolve("rapport.xml").toFile();

        assertThrows(IllegalArgumentException.class, () -> report().exporter("xml", target));
    }

    private static Rapport report() {
        Trajet trip = new Trajet(7, LocalDate.of(2026, 12, 1), LocalTime.of(8, 30),
                "Gare centrale", StatutTrajet.TERMINE);
        trip.setNomLigne("Ligne, spéciale");
        Bus bus = new Bus();
        bus.setCapacite(2);
        trip.setBus(bus);

        Inscription present = new Inscription();
        present.setStatut("CONFIRMEE");
        present.setStatutPresence(StatutPresence.PRESENT);
        Inscription absent = new Inscription();
        absent.setStatut("CONFIRMEE");
        absent.setStatutPresence(StatutPresence.ABSENT);
        trip.setInscriptions(List.of(present, absent));

        Incident incident = new Incident(3, TypeIncident.PANNE, "Description avec \"guillemets\"",
                LocalDateTime.of(2026, 12, 1, 9, 15));
        incident.setIdAffectation(7);
        incident.setGravite("MODEREE");
        incident.setStatut("OUVERT");

        return new Rapport(1, LocalDate.of(2026, 12, 1), LocalDate.of(2026, 12, 1),
                "Statistiques transport", List.of(trip), List.of(incident));
    }
}
