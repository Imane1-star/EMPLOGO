package com.emplogo.model;

import java.awt.Color;
import java.io.BufferedWriter;
import java.io.File;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.time.LocalDate;
import java.time.LocalTime;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

import org.apache.pdfbox.pdmodel.PDDocument;
import org.apache.pdfbox.pdmodel.PDPage;
import org.apache.pdfbox.pdmodel.PDPageContentStream;
import org.apache.pdfbox.pdmodel.common.PDRectangle;
import org.apache.pdfbox.pdmodel.font.PDFont;
import org.apache.pdfbox.pdmodel.font.PDType1Font;
import org.apache.pdfbox.pdmodel.font.Standard14Fonts;

import com.emplogo.model.enums.StatutPresence;

final class RapportExporter {
    private static final DateTimeFormatter DATE_FORMAT = DateTimeFormatter.ofPattern("dd/MM/yyyy");
    private static final DateTimeFormatter TIME_FORMAT = DateTimeFormatter.ofPattern("HH:mm");
    private static final DateTimeFormatter DATE_TIME_FORMAT =
            DateTimeFormatter.ofPattern("dd/MM/yyyy HH:mm");

    private static final float PDF_MARGIN = 48;
    private static final float PDF_FONT_SIZE = 8.5f;
    private static final float PDF_LINE_HEIGHT = 10.5f;
    private static final float PDF_CELL_PADDING = 4;
    private static final float PDF_CONTENT_WIDTH = PDRectangle.A4.getWidth() - PDF_MARGIN * 2;
    private static final Color PDF_HEADER_COLOR = new Color(237, 230, 240);
    private static final Color PDF_BORDER_COLOR = new Color(190, 182, 194);

    private static final String[] SUMMARY_HEADERS = {"Indicateur", "Valeur"};
    private static final String[] TRIP_HEADERS = {
            "Trajet", "Date", "Départ", "Ligne", "Destination", "Statut", "Inscrits", "Places", "P/R", "Abs."
    };
    private static final float[] TRIP_WIDTHS = {32, 53, 35, 125, 75, 48, 32, 32, 40, 27};
    private static final String[] INCIDENT_HEADERS = {
            "Date / heure", "Trajet", "Type", "Gravité", "Statut", "Description"
    };
    private static final float[] INCIDENT_WIDTHS = {65, 40, 75, 60, 55, 204};

    private RapportExporter() {
    }

    static File export(Rapport report, String format, File destination) throws IOException {
        String extension = normalizeFormat(format);
        File output = destination == null
                ? new File("rapport_" + report.getIdRapport() + "." + extension)
                : withExtension(destination, extension);
        if (extension.equals("csv")) writeCsv(report, output);
        else writePdf(report, output);
        return output;
    }

    private static void writeCsv(Rapport report, File destination) throws IOException {
        try (BufferedWriter writer = Files.newBufferedWriter(destination.toPath(), StandardCharsets.UTF_8)) {
            writeCsvTable(writer, "SYNTHÈSE", SUMMARY_HEADERS, summaryRows(report));
            writer.newLine();
            writeCsvTable(writer, "TRAJETS", TRIP_HEADERS, tripRows(report));
            writer.newLine();
            writeCsvTable(writer, "INCIDENTS", INCIDENT_HEADERS, incidentRows(report));
        }
    }

    private static void writeCsvTable(BufferedWriter writer, String title, String[] headers,
                                     List<String[]> rows) throws IOException {
        writeCsvRow(writer, title);
        writeCsvRow(writer, headers);
        if (rows.isEmpty()) {
            String[] emptyRow = new String[headers.length];
            emptyRow[0] = "Aucune donnée";
            writeCsvRow(writer, emptyRow);
            return;
        }
        for (String[] row : rows) writeCsvRow(writer, row);
    }

    private static List<String[]> summaryRows(Rapport report) {
        return List.of(
                new String[]{"Rapport", value(report.getType())},
                new String[]{"Période", format(report.getPeriodeDebut()) + " - " + format(report.getPeriodeFin())},
                new String[]{"Nombre de trajets", String.valueOf(report.calculerNbTrajets())},
                new String[]{"Taux de présence (%)", decimal(report.calculerTauxPresence())},
                new String[]{"Taux de remplissage (%)", decimal(report.calculerTauxRemplissage())},
                new String[]{"Nombre d’incidents", String.valueOf(report.getIncidents().size())});
    }

    private static List<String[]> tripRows(Rapport report) {
        if (report.getTrajets() == null) return List.of();
        return report.getTrajets().stream().map(trajet -> {
            List<Inscription> inscriptions = confirmedInscriptions(trajet);
            int attended = countByStatus(inscriptions, StatutPresence.PRESENT)
                    + countByStatus(inscriptions, StatutPresence.RETARD);
            return new String[]{
                    "T" + trajet.getIdTrajet(), format(trajet.getDate()), format(trajet.getHeureDepart()),
                    value(trajet.getNomLigne()), value(trajet.getDestination()),
                    trajet.getStatut() == null ? "" : trajet.getStatut().libelle(),
                    String.valueOf(inscriptions.size()), String.valueOf(capacity(trajet)),
                    String.valueOf(attended), String.valueOf(countByStatus(inscriptions, StatutPresence.ABSENT))
            };
        }).toList();
    }

    private static List<String[]> incidentRows(Rapport report) {
        return report.getIncidents().stream().map(incident -> new String[]{
                format(incident.getDateHeure()), "T" + incident.getIdAffectation(),
                incident.getType() == null ? "" : incident.getType().libelle(),
                Incident.graviteLabel(incident.getGravite()), Incident.statutLabel(incident.getStatut()),
                value(incident.getDescription())
        }).toList();
    }

    private static void writePdf(Rapport report, File destination) throws IOException {
        try (PDDocument document = new PDDocument()) {
            PDFont regular = new PDType1Font(Standard14Fonts.FontName.HELVETICA);
            PDFont bold = new PDType1Font(Standard14Fonts.FontName.HELVETICA_BOLD);
            try (PdfTableWriter writer = new PdfTableWriter(document, regular, bold)) {
                writer.addHeading("RAPPORT - " + value(report.getType()));
                writer.addSubtitle("Période du " + format(report.getPeriodeDebut())
                        + " au " + format(report.getPeriodeFin()));
                writer.addTable("SYNTHÈSE", SUMMARY_HEADERS, new float[]{380, 119}, summaryRows(report));
                writer.addTable("TRAJETS", TRIP_HEADERS, TRIP_WIDTHS, tripRows(report));
                writer.addTable("INCIDENTS", INCIDENT_HEADERS, INCIDENT_WIDTHS, incidentRows(report));
            }
            document.save(destination);
        }
    }

    private static void writeCsvRow(BufferedWriter writer, String... values) throws IOException {
        StringBuilder row = new StringBuilder();
        for (int i = 0; i < values.length; i++) {
            if (i > 0) row.append(',');
            row.append('"').append(value(values[i]).replace("\"", "\"\"")).append('"');
        }
        writer.write(row.toString());
        writer.newLine();
    }

    private static List<Inscription> confirmedInscriptions(Trajet trajet) {
        if (trajet == null || trajet.getInscriptions() == null) return List.of();
        return trajet.getInscriptions().stream()
                .filter(inscription -> inscription != null && "CONFIRMEE".equals(inscription.getStatut()))
                .toList();
    }

    private static int capacity(Trajet trajet) {
        return trajet.getBus() == null ? 0 : trajet.getBus().getCapacite();
    }

    private static int countByStatus(List<Inscription> inscriptions, StatutPresence status) {
        return (int) inscriptions.stream()
                .filter(inscription -> inscription.getStatutPresence() == status)
                .count();
    }

    private static String normalizeFormat(String format) {
        if (format == null) throw new IllegalArgumentException("Le format d’export est obligatoire.");
        String normalized = format.trim().toLowerCase(Locale.ROOT);
        if (!normalized.equals("csv") && !normalized.equals("pdf")) {
            throw new IllegalArgumentException("Format d’export non pris en charge : " + format);
        }
        return normalized;
    }

    private static File withExtension(File destination, String extension) {
        if (destination == null) throw new IllegalArgumentException("Le fichier de destination est obligatoire.");
        String name = destination.getName();
        int dot = name.lastIndexOf('.');
        if (dot > 0) name = name.substring(0, dot);
        File parent = destination.getAbsoluteFile().getParentFile();
        return new File(parent, name + "." + extension);
    }

    private static String decimal(double number) {
        return String.format(Locale.ROOT, "%.1f", number);
    }

    private static String format(LocalDate date) {
        return date == null ? "" : date.format(DATE_FORMAT);
    }

    private static String format(LocalTime time) {
        return time == null ? "" : time.format(TIME_FORMAT);
    }

    private static String format(java.time.LocalDateTime dateTime) {
        return dateTime == null ? "" : dateTime.format(DATE_TIME_FORMAT);
    }

    private static String value(String text) {
        return text == null ? "" : text.replace('\r', ' ').replace('\n', ' ');
    }

    private static final class PdfTableWriter implements AutoCloseable {
        private final PDDocument document;
        private final PDFont regular;
        private final PDFont bold;
        private PDPageContentStream stream;
        private float y;

        private PdfTableWriter(PDDocument document, PDFont regular, PDFont bold) throws IOException {
            this.document = document;
            this.regular = regular;
            this.bold = bold;
            newPage();
        }

        private void addHeading(String text) throws IOException {
            ensureSpace(28);
            writeText(text, bold, 16, PDF_MARGIN, y - 16);
            y -= 26;
        }

        private void addSubtitle(String text) throws IOException {
            ensureSpace(20);
            writeText(text, regular, 10, PDF_MARGIN, y - 10);
            y -= 22;
        }

        private void addTable(String title, String[] headers, float[] widths,
                              List<String[]> rows) throws IOException {
            ensureSpace(44);
            writeText(title, bold, 11, PDF_MARGIN, y - 11);
            y -= 17;

            RowLayout header = layout(headers, widths, bold);
            drawRow(header, widths, true);
            if (rows.isEmpty()) {
                String[] emptyRow = new String[headers.length];
                emptyRow[0] = "Aucune donnée";
                drawRow(layout(emptyRow, widths, regular), widths, false);
                y -= 10;
                return;
            }

            for (String[] row : rows) {
                RowLayout layout = layout(row, widths, regular);
                if (y - layout.height() < PDF_MARGIN) {
                    newPage();
                    writeText(title + " (suite)", bold, 11, PDF_MARGIN, y - 11);
                    y -= 17;
                    drawRow(header, widths, true);
                }
                drawRow(layout, widths, false);
            }
            y -= 10;
        }

        private RowLayout layout(String[] values, float[] widths, PDFont font) throws IOException {
            List<List<String>> cells = new ArrayList<>(widths.length);
            int maxLines = 1;
            for (int i = 0; i < widths.length; i++) {
                List<String> wrapped = wrapCell(i < values.length ? values[i] : "", widths[i], font);
                cells.add(wrapped);
                maxLines = Math.max(maxLines, wrapped.size());
            }
            return new RowLayout(cells, maxLines * PDF_LINE_HEIGHT + PDF_CELL_PADDING * 2);
        }

        private void drawRow(RowLayout row, float[] widths, boolean header) throws IOException {
            float bottom = y - row.height();
            float x = PDF_MARGIN;
            for (int i = 0; i < widths.length; i++) {
                float width = widths[i];
                if (header) {
                    stream.setNonStrokingColor(PDF_HEADER_COLOR);
                    stream.addRect(x, bottom, width, row.height());
                    stream.fill();
                }
                stream.setStrokingColor(PDF_BORDER_COLOR);
                stream.addRect(x, bottom, width, row.height());
                stream.stroke();

                stream.setNonStrokingColor(Color.BLACK);
                writeCellText(row.cells().get(i), header ? bold : regular,
                        x + PDF_CELL_PADDING, y - PDF_CELL_PADDING - PDF_FONT_SIZE);
                x += width;
            }
            y = bottom;
        }

        private void writeCellText(List<String> lines, PDFont font, float x, float baseline) throws IOException {
            stream.beginText();
            stream.setFont(font, PDF_FONT_SIZE);
            stream.newLineAtOffset(x, baseline);
            for (int i = 0; i < lines.size(); i++) {
                stream.showText(lines.get(i));
                if (i < lines.size() - 1) stream.newLineAtOffset(0, -PDF_LINE_HEIGHT);
            }
            stream.endText();
        }

        private void writeText(String text, PDFont font, float size, float x, float baseline) throws IOException {
            stream.beginText();
            stream.setNonStrokingColor(Color.BLACK);
            stream.setFont(font, size);
            stream.newLineAtOffset(x, baseline);
            stream.showText(pdfSafe(text));
            stream.endText();
        }

        private List<String> wrapCell(String value, float width, PDFont font) throws IOException {
            String text = pdfSafe(value).trim();
            if (text.isEmpty()) return List.of("");

            List<String> lines = new ArrayList<>();
            StringBuilder line = new StringBuilder();
            for (String word : text.split("\\s+")) {
                while (textWidth(word, font) > width - PDF_CELL_PADDING * 2) {
                    if (line.length() > 0) {
                        lines.add(line.toString());
                        line.setLength(0);
                    }
                    int split = fittingPrefix(word, width - PDF_CELL_PADDING * 2, font);
                    lines.add(word.substring(0, split));
                    word = word.substring(split);
                }

                String candidate = line.length() == 0 ? word : line + " " + word;
                if (line.length() > 0 && textWidth(candidate, font) > width - PDF_CELL_PADDING * 2) {
                    lines.add(line.toString());
                    line.setLength(0);
                }
                if (line.length() > 0) line.append(' ');
                line.append(word);
            }
            if (line.length() > 0) lines.add(line.toString());
            return lines.isEmpty() ? List.of("") : lines;
        }

        private int fittingPrefix(String text, float width, PDFont font) throws IOException {
            int fitting = 1;
            for (int i = 1; i <= text.length(); i++) {
                if (textWidth(text.substring(0, i), font) > width) break;
                fitting = i;
            }
            return fitting;
        }

        private float textWidth(String text, PDFont font) throws IOException {
            return font.getStringWidth(text) * PDF_FONT_SIZE / 1000;
        }

        private void ensureSpace(float height) throws IOException {
            if (y - height < PDF_MARGIN) newPage();
        }

        private void newPage() throws IOException {
            if (stream != null) stream.close();
            PDPage page = new PDPage(PDRectangle.A4);
            document.addPage(page);
            stream = new PDPageContentStream(document, page);
            y = page.getMediaBox().getHeight() - PDF_MARGIN;
        }

        @Override
        public void close() throws IOException {
            if (stream != null) {
                stream.close();
                stream = null;
            }
        }
    }

    private record RowLayout(List<List<String>> cells, float height) {}

    private static String pdfSafe(String value) {
        String normalized = (value == null ? "" : value)
                .replace("’", "'").replace("œ", "oe").replace("Œ", "OE")
                .replace("“", "\"").replace("”", "\"")
                .replace("–", "-").replace("—", "-").replace("…", "...")
                .replace("€", "EUR").replace('\t', ' ').replace('\r', ' ').replace('\n', ' ');
        StringBuilder safe = new StringBuilder();
        normalized.codePoints().forEach(codePoint -> {
            if (codePoint >= 32 && codePoint <= 126 || codePoint >= 160 && codePoint <= 255) {
                safe.appendCodePoint(codePoint);
            } else {
                safe.append('?');
            }
        });
        return safe.toString();
    }
}
