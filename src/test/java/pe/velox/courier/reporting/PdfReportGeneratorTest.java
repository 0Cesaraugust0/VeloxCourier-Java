package pe.velox.courier.reporting;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.List;
import java.util.Map;
import org.apache.pdfbox.Loader;
import org.junit.jupiter.api.Test;

class PdfReportGeneratorTest {
    @Test
    void createsAReadablePdfWithSummaryAndDetails() throws Exception {
        Map<String, Object> report = Map.ofEntries(
                Map.entry("codigo", "INF-TEST"),
                Map.entry("tipo_label", "Reporte formal operativo"),
                Map.entry("generado_en", "2026-07-18T10:00:00"),
                Map.entry("version", "V 1.0"),
                Map.entry("area", "Administracion / Operaciones"),
                Map.entry("emisor", Map.of("nombre", "Administrador", "rol", "admin")),
                Map.entry("resumen", Map.of("total", 10, "entregados", 9, "incidencias", 1)),
                Map.entry("lectura_ejecutiva", "El periodo presenta una operacion estable."),
                Map.entry("conclusion", "Corresponde mantener el seguimiento."),
                Map.entry("ordenes", List.of(Map.of("codigo", "C-1001", "fecha", "2026-07-18",
                        "cliente", "Cliente", "estado", "entregado", "motorizado", "Repartidor")))
        );

        byte[] bytes = new PdfReportGenerator().generate(report, null);
        assertTrue(bytes.length > 1_000);
        assertEquals("%PDF", new String(bytes, 0, 4));
        try (var document = Loader.loadPDF(bytes)) {
            assertTrue(document.getNumberOfPages() >= 1);
        }
    }
}
