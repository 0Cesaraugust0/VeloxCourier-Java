package pe.velox.courier.web;

import jakarta.ejb.EJB;
import jakarta.inject.Inject;
import jakarta.servlet.annotation.WebServlet;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import java.io.IOException;
import java.lang.management.ManagementFactory;
import java.time.Instant;
import java.util.Map;
import pe.velox.courier.monitoring.ApplicationMetrics;
import pe.velox.courier.service.SystemService;

@WebServlet(urlPatterns = { "/api/health/live", "/api/health/ready", "/api/ping", "/api/metrics" })
public class SystemServlet extends ApiServlet {
    @EJB SystemService system;
    @Inject ApplicationMetrics metrics;

    @Override protected void doGet(HttpServletRequest request, HttpServletResponse response) throws IOException {
        String path = request.getServletPath();
        if ("/api/health/live".equals(path)) {
            ok(response, Map.of("ok", true, "service", "velox-courier-jakarta",
                    "uptimeSeconds", ManagementFactory.getRuntimeMXBean().getUptime() / 1000,
                    "timestamp", Instant.now().toString())); return;
        }
        if ("/api/health/ready".equals(path)) {
            boolean ready = system.databaseReady();
            send(response, ready ? 200 : 503, Map.of("ok", ready,
                    "database", ready ? "connected" : "unavailable", "timestamp", Instant.now().toString())); return;
        }
        if ("/api/ping".equals(path)) {
            ok(response, Map.of("ok", true, "mensaje", "Velox Courier API funcionando", "fecha", Instant.now().toString())); return;
        }
        if ("/api/metrics".equals(path)) {
            String expected = System.getenv("MONITORING_TOKEN");
            String provided = request.getHeader("Authorization");
            if (expected != null && !expected.isBlank() && !("Bearer " + expected).equals(provided)) {
                send(response, 401, Map.of("error", "Token de monitoreo requerido")); return;
            }
            response.setStatus(200); response.setCharacterEncoding("UTF-8");
            response.setContentType("text/plain; version=0.0.4"); response.getWriter().write(metrics.prometheus()); return;
        }
        send(response, 404, Map.of("error", "Recurso no encontrado"));
    }
}
