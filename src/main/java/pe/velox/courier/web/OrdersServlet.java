package pe.velox.courier.web;

import com.fasterxml.jackson.databind.JsonNode;
import jakarta.ejb.EJB;
import jakarta.servlet.annotation.WebServlet;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import java.io.IOException;
import java.time.LocalDate;
import java.util.Map;
import pe.velox.courier.domain.Order;
import pe.velox.courier.security.Access;
import pe.velox.courier.security.AuthenticatedUser;
import pe.velox.courier.service.OrderService;

@WebServlet(urlPatterns = "/api/ordenes/*")
public class OrdersServlet extends ApiServlet {
    @EJB
    OrderService orders;

    @Override
    protected void doGet(HttpServletRequest request, HttpServletResponse response) throws IOException {
        try {
            AuthenticatedUser user = Access.user(request);
            String[] path = pathParts(request.getPathInfo());
            if (path.length == 0) {
                LocalDate date = parseOptionalDate(request.getParameter("fecha"));
                ok(response, orders.list(date, user));
            } else if (path.length == 1) {
                ok(response, orders.get(idFromPath(request.getPathInfo(), 0), user));
            } else {
                throw new ApiException(404, "Recurso no encontrado");
            }
        } catch (Throwable error) { fail(response, error); }
    }

    @Override
    protected void doPost(HttpServletRequest request, HttpServletResponse response) throws IOException {
        try {
            Access.operator(request);
            if (pathParts(request.getPathInfo()).length != 0) throw new ApiException(404, "Recurso no encontrado");
            Order order = orders.create(body(request));
            created(response, Map.of("id", order.getId(), "codigo", order.getCodigo()));
        } catch (Throwable error) { fail(response, error); }
    }

    @Override
    protected void doPatch(HttpServletRequest request, HttpServletResponse response) throws IOException {
        try {
            AuthenticatedUser user = Access.user(request);
            String[] path = pathParts(request.getPathInfo());
            if (path.length != 2) throw new ApiException(404, "Recurso no encontrado");
            long id = idFromPath(request.getPathInfo(), 0);
            JsonNode data = body(request);
            switch (path[1]) {
                case "estado" -> orders.updateState(id, text(data, "estado"), text(data, "metodoPago", ""), user);
                case "contacto" -> {
                    Access.operator(request);
                    orders.updateContact(id, text(data, "telefono"), text(data, "telefono2"));
                }
                case "completo" -> {
                    Access.operator(request);
                    orders.updateAll(id, data);
                }
                case "asignar" -> {
                    Access.operator(request);
                    orders.assign(id, text(data, "motorizado"));
                }
                default -> throw new ApiException(404, "Recurso no encontrado");
            }
            success(response);
        } catch (Throwable error) { fail(response, error); }
    }

    private LocalDate parseOptionalDate(String value) {
        if (value == null || value.isBlank()) return null;
        try { return LocalDate.parse(value); }
        catch (Exception error) { throw new ApiException(400, "Fecha invalida"); }
    }
}
