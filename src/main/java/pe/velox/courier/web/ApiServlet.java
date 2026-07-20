package pe.velox.courier.web;

import com.fasterxml.jackson.databind.JsonNode;
import jakarta.inject.Inject;
import jakarta.servlet.http.HttpServlet;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import java.io.IOException;
import java.math.BigDecimal;
import java.nio.charset.StandardCharsets;
import java.time.LocalDate;
import java.util.LinkedHashMap;
import java.util.Map;

public abstract class ApiServlet extends HttpServlet {
    @Inject
    protected JsonCodec json;

    protected JsonNode body(HttpServletRequest request) throws IOException {
        JsonNode node = json.readTree(request.getInputStream());
        return node == null ? json.mapper().createObjectNode() : node;
    }

    @Override
    protected void service(HttpServletRequest request, HttpServletResponse response) throws IOException {
        if ("PATCH".equalsIgnoreCase(request.getMethod())) {
            doPatch(request, response);
            return;
        }
        try {
            super.service(request, response);
        } catch (jakarta.servlet.ServletException error) {
            fail(response, error);
        }
    }

    protected void doPatch(HttpServletRequest request, HttpServletResponse response) throws IOException {
        response.sendError(HttpServletResponse.SC_METHOD_NOT_ALLOWED);
    }

    protected void send(HttpServletResponse response, int status, Object value) throws IOException {
        response.setStatus(status);
        response.setCharacterEncoding(StandardCharsets.UTF_8.name());
        response.setContentType("application/json");
        response.getWriter().write(json.write(value));
    }

    protected void ok(HttpServletResponse response, Object value) throws IOException {
        send(response, HttpServletResponse.SC_OK, value);
    }

    protected void created(HttpServletResponse response, Object value) throws IOException {
        send(response, HttpServletResponse.SC_CREATED, value);
    }

    protected void success(HttpServletResponse response) throws IOException {
        ok(response, Map.of("ok", true));
    }

    protected void fail(HttpServletResponse response, Throwable error) throws IOException {
        if (error instanceof ApiException apiError) {
            send(response, apiError.status(), Map.of("error", apiError.getMessage()));
            return;
        }
        getServletContext().log("Error procesando API", error);
        send(response, HttpServletResponse.SC_INTERNAL_SERVER_ERROR,
                Map.of("error", "No fue posible completar la operacion"));
    }

    protected String text(JsonNode node, String field) {
        JsonNode value = node.get(field);
        return value == null || value.isNull() ? null : value.asText().trim();
    }

    protected String text(JsonNode node, String field, String fallback) {
        String value = text(node, field);
        return value == null || value.isBlank() ? fallback : value;
    }

    protected Integer integer(JsonNode node, String field) {
        JsonNode value = node.get(field);
        return value == null || value.isNull() || value.asText().isBlank() ? null : value.asInt();
    }

    protected Long longValue(JsonNode node, String field) {
        JsonNode value = node.get(field);
        return value == null || value.isNull() || value.asText().isBlank() ? null : value.asLong();
    }

    protected BigDecimal decimal(JsonNode node, String field) {
        JsonNode value = node.get(field);
        if (value == null || value.isNull() || value.asText().isBlank()) return BigDecimal.ZERO;
        try {
            return new BigDecimal(value.asText());
        } catch (NumberFormatException error) {
            throw new ApiException(400, "El campo " + field + " debe ser numerico");
        }
    }

    protected LocalDate date(JsonNode node, String field) {
        String value = text(node, field);
        if (value == null) return null;
        try {
            return LocalDate.parse(value);
        } catch (Exception error) {
            throw new ApiException(400, "El campo " + field + " debe usar el formato AAAA-MM-DD");
        }
    }

    protected boolean bool(JsonNode node, String field, boolean fallback) {
        JsonNode value = node.get(field);
        return value == null || value.isNull() ? fallback : value.asBoolean();
    }

    protected long idFromPath(String path, int position) {
        String[] parts = pathParts(path);
        if (position >= parts.length) throw new ApiException(404, "Recurso no encontrado");
        try {
            return Long.parseLong(parts[position]);
        } catch (NumberFormatException error) {
            throw new ApiException(400, "Identificador invalido");
        }
    }

    protected String[] pathParts(String pathInfo) {
        if (pathInfo == null || pathInfo.equals("/")) return new String[0];
        return java.util.Arrays.stream(pathInfo.split("/"))
                .filter(part -> !part.isBlank())
                .toArray(String[]::new);
    }

    protected Map<String, Object> result(String key, Object value) {
        Map<String, Object> result = new LinkedHashMap<>();
        result.put(key, value);
        return result;
    }
}
