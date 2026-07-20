package pe.velox.courier.reporting;

import jakarta.enterprise.context.ApplicationScoped;
import java.awt.Color;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.text.Normalizer;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import org.apache.pdfbox.pdmodel.PDDocument;
import org.apache.pdfbox.pdmodel.PDPage;
import org.apache.pdfbox.pdmodel.PDPageContentStream;
import org.apache.pdfbox.pdmodel.common.PDRectangle;
import org.apache.pdfbox.pdmodel.font.PDType1Font;
import org.apache.pdfbox.pdmodel.font.Standard14Fonts;
import org.apache.pdfbox.pdmodel.graphics.image.PDImageXObject;

@ApplicationScoped
public class PdfReportGenerator {
    private static final Color BLUE = new Color(26, 67, 117);
    private static final Color LIGHT_BLUE = new Color(229, 239, 249);
    private static final Color ORANGE = new Color(244, 135, 24);
    private static final Color TEXT = new Color(34, 45, 58);
    private static final Color MUTED = new Color(98, 112, 128);

    public byte[] generate(Map<String, Object> report, byte[] logoBytes) {
        try (PDDocument document = new PDDocument(); ByteArrayOutputStream output = new ByteArrayOutputStream()) {
            PDImageXObject logo = logoBytes == null ? null : PDImageXObject.createFromByteArray(document, logoBytes, "velox-logo");
            Writer writer = new Writer(document, logo, report);
            writer.header();
            writer.metadata();
            writer.summary();
            writer.details();
            writer.conclusion();
            writer.close();
            document.save(output);
            return output.toByteArray();
        } catch (IOException error) {
            throw new IllegalStateException("No se pudo generar el PDF", error);
        }
    }

    private static final class Writer {
        private static final float MARGIN = 42;
        private static final float WIDTH = PDRectangle.A4.getWidth();
        private static final float HEIGHT = PDRectangle.A4.getHeight();
        private final PDDocument document;
        private final PDImageXObject logo;
        private final Map<String, Object> report;
        private final PDType1Font regular = new PDType1Font(Standard14Fonts.FontName.HELVETICA);
        private final PDType1Font bold = new PDType1Font(Standard14Fonts.FontName.HELVETICA_BOLD);
        private PDPageContentStream stream;
        private float y;
        private int pageNumber;

        Writer(PDDocument document, PDImageXObject logo, Map<String, Object> report) {
            this.document = document;
            this.logo = logo;
            this.report = report;
        }

        void header() throws IOException {
            newPage();
        }

        void metadata() throws IOException {
            section("Identidad del informe");
            @SuppressWarnings("unchecked") Map<String, Object> emitter = (Map<String, Object>) report.getOrDefault("emisor", Map.of());
            row("Codigo", report.get("codigo"), "Emisor", emitter.get("nombre"));
            row("Rol", emitter.get("rol"), "Area", report.get("area"));
            row("Emision", report.get("generado_en"), "Version", report.get("version"));
            gap(7);
        }

        void summary() throws IOException {
            section("Resumen e indicadores");
            Map<String, Object> values = mainSummary();
            if (values.isEmpty()) {
                paragraph(String.valueOf(report.getOrDefault("lectura_ejecutiva", "Informe emitido por Velox Courier.")), 10, TEXT);
                return;
            }
            int index = 0;
            for (Map.Entry<String, Object> entry : values.entrySet()) {
                if (index++ >= 12) break;
                ensure(22);
                stream.setNonStrokingColor(index % 2 == 0 ? Color.WHITE : LIGHT_BLUE);
                stream.addRect(MARGIN, y - 16, WIDTH - MARGIN * 2, 20);
                stream.fill();
                text(human(entry.getKey()), MARGIN + 7, y - 10, 9, bold, TEXT);
                text(format(entry.getValue()), WIDTH - MARGIN - 190, y - 10, 9, regular, TEXT);
                y -= 20;
            }
            gap(9);
            paragraph(String.valueOf(report.getOrDefault("lectura_ejecutiva", "")), 9, MUTED);
        }

        void details() throws IOException {
            Object strategic = report.get("estrategico");
            if (strategic instanceof Map<?, ?> strategicMap) {
                annualDetails(strategicMap);
                return;
            }
            Object comparisons = report.get("comparaciones");
            if (comparisons instanceof Map<?, ?> comparisonMap) {
                comparisonDetails(comparisonMap);
                return;
            }
            Object source = report.get("detalle");
            if (!(source instanceof List<?> list) || list.isEmpty()) source = report.get("ordenes");
            if (!(source instanceof List<?> rows) || rows.isEmpty()) return;
            section("Detalle de pedidos");
            tableHeader(new String[] { "Codigo", "Fecha", "Destinatario", "Estado", "Motorizado" },
                    new float[] { 62, 64, 150, 84, 112 });
            int shown = 0;
            for (Object value : rows) {
                if (!(value instanceof Map<?, ?> row) || shown++ >= 30) break;
                ensure(23);
                tableRow(new Object[] { row.get("codigo"), row.get("fecha"),
                                first(row, "cliente", "dest_nombre"), row.get("estado"), row.get("motorizado") },
                        new float[] { 62, 64, 150, 84, 112 });
            }
            if (rows.size() > shown) paragraph("Se muestran " + shown + " registros de " + rows.size()
                    + ". El sistema conserva el detalle completo.", 8, MUTED);
        }

        void conclusion() throws IOException {
            section("Conclusion");
            paragraph(String.valueOf(report.getOrDefault("conclusion", "Documento emitido desde el sistema Velox Courier.")), 10, TEXT);
            gap(25);
            ensure(52);
            float lineWidth = 175;
            stream.setStrokingColor(MUTED);
            stream.moveTo(MARGIN, y); stream.lineTo(MARGIN + lineWidth, y); stream.stroke();
            stream.moveTo(WIDTH - MARGIN - lineWidth, y); stream.lineTo(WIDTH - MARGIN, y); stream.stroke();
            text("Responsable de emision", MARGIN + 28, y - 13, 8, regular, MUTED);
            text("Supervisor de operaciones", WIDTH - MARGIN - lineWidth + 22, y - 13, 8, regular, MUTED);
        }

        void close() throws IOException {
            if (stream != null) {
                footer();
                stream.close();
            }
        }

        private void annualDetails(Map<?, ?> strategic) throws IOException {
            Object statistics = strategic.get("estadisticos");
            if (!(statistics instanceof Map<?, ?> items) || items.isEmpty()) return;
            section("Maximo, minimo y promedio mensual");
            tableHeader(new String[] { "Indicador", "Maximo", "Mes max.", "Minimo", "Promedio" },
                    new float[] { 155, 75, 80, 75, 87 });
            for (Map.Entry<?, ?> entry : items.entrySet()) {
                if (!(entry.getValue() instanceof Map<?, ?> stat)) continue;
                ensure(23);
                tableRow(new Object[] { human(String.valueOf(entry.getKey())), stat.get("maximo"),
                                stat.get("mes_maximo"), stat.get("minimo"), stat.get("promedio") },
                        new float[] { 155, 75, 80, 75, 87 });
            }
        }

        private void comparisonDetails(Map<?, ?> comparisons) throws IOException {
            for (String key : List.of("mensual", "trimestral")) {
                Object value = comparisons.get(key);
                if (!(value instanceof Map<?, ?> comparison)) continue;
                section("Comparacion " + key);
                Map<?, ?> current = comparison.get("actual") instanceof Map<?, ?> map ? map : Map.of();
                Map<?, ?> previous = comparison.get("anterior") instanceof Map<?, ?> map ? map : Map.of();
                tableHeader(new String[] { "Indicador", "Periodo actual", "Periodo anterior" },
                        new float[] { 220, 126, 126 });
                for (String metric : List.of("total", "entregados", "tasa_entrega", "incidencias", "monto_gestionado")) {
                    ensure(23);
                    tableRow(new Object[] { human(metric), current.get(metric), previous.get(metric) },
                            new float[] { 220, 126, 126 });
                }
            }
        }

        private Map<String, Object> mainSummary() {
            Object summary = report.get("resumen");
            if (summary instanceof Map<?, ?> source) return scalarMap(source);
            Object strategic = report.get("estrategico");
            if (strategic instanceof Map<?, ?> source) {
                Object annual = source.get("resumen_anual");
                if (annual instanceof Map<?, ?> map) return scalarMap(map);
                Object continuity = source.get("resumen_continuidad");
                if (continuity instanceof Map<?, ?> map) return scalarMap(map);
            }
            Object comparisons = report.get("comparaciones");
            if (comparisons instanceof Map<?, ?> source && source.get("mensual") instanceof Map<?, ?> monthly
                    && monthly.get("actual") instanceof Map<?, ?> actual) return scalarMap(actual);
            return Map.of();
        }

        private Map<String, Object> scalarMap(Map<?, ?> source) {
            Map<String, Object> result = new LinkedHashMap<>();
            source.forEach((key, value) -> {
                if (!(value instanceof Map<?, ?>) && !(value instanceof List<?>)) result.put(String.valueOf(key), value);
            });
            return result;
        }

        private void newPage() throws IOException {
            if (stream != null) { footer(); stream.close(); }
            PDPage page = new PDPage(PDRectangle.A4);
            document.addPage(page);
            stream = new PDPageContentStream(document, page);
            pageNumber++;
            stream.setNonStrokingColor(BLUE);
            stream.addRect(0, HEIGHT - 104, WIDTH, 104);
            stream.fill();
            stream.setNonStrokingColor(ORANGE);
            stream.addRect(0, HEIGHT - 109, WIDTH, 5);
            stream.fill();
            if (logo != null) stream.drawImage(logo, MARGIN, HEIGHT - 91, 56, 56);
            float titleX = logo == null ? MARGIN : MARGIN + 68;
            text("VELOX COURIER", titleX, HEIGHT - 44, 10, bold, Color.WHITE);
            text(String.valueOf(report.getOrDefault("tipo_label", "Informe")), titleX, HEIGHT - 68, 17, bold, Color.WHITE);
            text(String.valueOf(report.getOrDefault("codigo", "")), titleX, HEIGHT - 85, 8, regular, Color.WHITE);
            y = HEIGHT - 136;
        }

        private void footer() throws IOException {
            stream.setStrokingColor(new Color(210, 217, 224));
            stream.moveTo(MARGIN, 32); stream.lineTo(WIDTH - MARGIN, 32); stream.stroke();
            text("Velox Courier | Documento generado por el sistema", MARGIN, 19, 7, regular, MUTED);
            text("Pagina " + pageNumber, WIDTH - MARGIN - 48, 19, 7, regular, MUTED);
        }

        private void section(String title) throws IOException {
            ensure(34);
            stream.setNonStrokingColor(LIGHT_BLUE);
            stream.addRect(MARGIN, y - 18, WIDTH - MARGIN * 2, 24);
            stream.fill();
            stream.setNonStrokingColor(ORANGE);
            stream.addRect(MARGIN, y - 18, 4, 24);
            stream.fill();
            text(title, MARGIN + 12, y - 11, 11, bold, BLUE);
            y -= 31;
        }

        private void row(String leftLabel, Object leftValue, String rightLabel, Object rightValue) throws IOException {
            ensure(18);
            text(leftLabel + ":", MARGIN, y, 8, bold, MUTED);
            text(format(leftValue), MARGIN + 74, y, 8, regular, TEXT);
            text(rightLabel + ":", 310, y, 8, bold, MUTED);
            text(format(rightValue), 363, y, 8, regular, TEXT);
            y -= 16;
        }

        private void tableHeader(String[] labels, float[] widths) throws IOException {
            ensure(24);
            stream.setNonStrokingColor(BLUE);
            stream.addRect(MARGIN, y - 17, sum(widths), 21);
            stream.fill();
            float x = MARGIN + 4;
            for (int i = 0; i < labels.length; i++) {
                text(labels[i], x, y - 10, 7.5f, bold, Color.WHITE);
                x += widths[i];
            }
            y -= 22;
        }

        private void tableRow(Object[] values, float[] widths) throws IOException {
            stream.setNonStrokingColor(pageNumber % 2 == 0 ? Color.WHITE : new Color(248, 250, 252));
            stream.addRect(MARGIN, y - 15, sum(widths), 20);
            stream.fill();
            float x = MARGIN + 4;
            for (int i = 0; i < values.length; i++) {
                text(clip(format(values[i]), widths[i], 7.5f), x, y - 9, 7.5f, regular, TEXT);
                x += widths[i];
            }
            y -= 20;
        }

        private void paragraph(String value, float size, Color color) throws IOException {
            List<String> lines = wrap(value, WIDTH - MARGIN * 2, size);
            for (String line : lines) {
                ensure(size + 6);
                text(line, MARGIN, y, size, regular, color);
                y -= size + 4;
            }
            y -= 4;
        }

        private void text(String value, float x, float baseline, float size, PDType1Font font, Color color) throws IOException {
            stream.beginText();
            stream.setFont(font, size);
            stream.setNonStrokingColor(color);
            stream.newLineAtOffset(x, baseline);
            stream.showText(safe(value));
            stream.endText();
        }

        private void ensure(float required) throws IOException {
            if (y - required < 48) newPage();
        }
        private void gap(float amount) throws IOException { ensure(amount); y -= amount; }
        private float sum(float[] widths) { float total = 0; for (float width : widths) total += width; return total; }
        private Object first(Map<?, ?> row, String first, String second) { return row.get(first) != null ? row.get(first) : row.get(second); }
        private String human(String key) {
            String result = key.replace('_', ' ');
            return Character.toUpperCase(result.charAt(0)) + result.substring(1);
        }
        private String format(Object value) {
            if (value == null) return "-";
            if (value instanceof Double number) return String.format(Locale.forLanguageTag("es-PE"), "%.2f", number);
            return String.valueOf(value);
        }
        private String clip(String value, float width, float size) {
            int max = Math.max(3, (int) (width / (size * 0.52f)));
            return value.length() <= max ? value : value.substring(0, max - 3) + "...";
        }
        private List<String> wrap(String value, float width, float size) {
            List<String> lines = new ArrayList<>();
            StringBuilder line = new StringBuilder();
            int max = Math.max(20, (int) (width / (size * 0.5f)));
            for (String word : safe(value).split("\\s+")) {
                if (line.length() > 0 && line.length() + word.length() + 1 > max) {
                    lines.add(line.toString()); line.setLength(0);
                }
                if (line.length() > 0) line.append(' ');
                line.append(word);
            }
            if (line.length() > 0) lines.add(line.toString());
            return lines.isEmpty() ? List.of("") : lines;
        }
        private String safe(String value) {
            if (value == null) return "-";
            String normalized = Normalizer.normalize(value, Normalizer.Form.NFC)
                    .replace('\n', ' ').replace('\r', ' ').replace('\t', ' ');
            return normalized.replaceAll("[^\\x20-\\xFF]", "?");
        }
    }
}
