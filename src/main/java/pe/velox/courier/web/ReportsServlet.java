package pe.velox.courier.web;

import jakarta.ejb.EJB;
import jakarta.inject.Inject;
import jakarta.servlet.annotation.WebServlet;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.util.Map;
import pe.velox.courier.reporting.PdfReportGenerator;
import pe.velox.courier.security.Access;
import pe.velox.courier.security.AuthenticatedUser;
import pe.velox.courier.service.ReportService;

@WebServlet(urlPatterns = "/api/informes/*")
public class ReportsServlet extends ApiServlet {
    @EJB ReportService reports;
    @Inject PdfReportGenerator pdf;

    @Override protected void doGet(HttpServletRequest request, HttpServletResponse response) throws IOException {
        try {
            Access.office(request);
            String[] path = pathParts(request.getPathInfo());
            if (path.length == 1 && "catalogos".equals(path[0])) {
                ok(response, reports.catalogs()); return;
            }
            if (path.length == 1 && "buscar-pedidos".equals(path[0])) {
                ok(response, Map.of("resultados", reports.searchOrders(request.getParameter("q")))); return;
            }
            if (path.length == 2 && "pdf".equals(path[1])) {
                Map<String, Object> report = reports.snapshot(path[0]);
                byte[] logo = null;
                try (InputStream input = getServletContext().getResourceAsStream("/img/velox_logo_reporte.png")) {
                    if (input != null) logo = input.readAllBytes();
                }
                byte[] bytes = pdf.generate(report, logo);
                String fileName = String.valueOf(report.getOrDefault("nombre_archivo", "Velox_Informe.pdf"));
                response.setStatus(200);
                response.setContentType("application/pdf");
                response.setContentLength(bytes.length);
                response.setHeader("Content-Disposition", "attachment; filename=\"" + safeFileName(fileName) + "\"");
                response.getOutputStream().write(bytes);
                return;
            }
            throw new ApiException(404, "Recurso no encontrado");
        } catch (Throwable error) { fail(response, error); }
    }

    @Override protected void doPost(HttpServletRequest request, HttpServletResponse response) throws IOException {
        try {
            AuthenticatedUser user = Access.office(request);
            String[] path = pathParts(request.getPathInfo());
            if (path.length != 1 || !"generar".equals(path[0])) throw new ApiException(404, "Recurso no encontrado");
            ok(response, reports.generate(body(request), user));
        } catch (Throwable error) { fail(response, error); }
    }

    private String safeFileName(String value) { return value.replaceAll("[^A-Za-z0-9._-]", "_"); }
}
