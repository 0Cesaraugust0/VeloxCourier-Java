package pe.velox.courier.web;

import com.fasterxml.jackson.databind.JsonNode;
import jakarta.ejb.EJB;
import jakarta.servlet.annotation.WebServlet;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import java.io.IOException;
import java.time.LocalDate;
import java.util.List;
import java.util.Map;
import pe.velox.courier.security.Access;
import pe.velox.courier.security.AuthenticatedUser;
import pe.velox.courier.service.CatalogService;

@WebServlet(urlPatterns = "/api/tiendas/*")
public class StoresServlet extends ApiServlet {
    @EJB CatalogService catalog;

    @Override protected void doGet(HttpServletRequest request, HttpServletResponse response) throws IOException {
        try {
            AuthenticatedUser user = Access.user(request);
            String[] path = pathParts(request.getPathInfo());
            if (path.length == 0) {
                List<Map<String, Object>> stores = catalog.listStores();
                if ("tienda".equals(user.rol())) stores = stores.stream()
                        .filter(row -> ((Number) row.get("id")).intValue() == valueOrMinusOne(user.idTienda())).toList();
                ok(response, stores);
                return;
            }
            if (path.length == 1 && "resumen".equals(path[0])) {
                Access.office(request);
                ok(response, catalog.storeSummary(parseDate(request.getParameter("fecha"))));
                return;
            }
            if (path.length == 2 && "ordenes".equals(path[1])) {
                int id = Math.toIntExact(idFromPath(request.getPathInfo(), 0));
                if (!user.isOffice() && !("tienda".equals(user.rol()) && id == valueOrMinusOne(user.idTienda()))) {
                    throw new ApiException(403, "No tienes acceso a los pedidos de esta tienda");
                }
                ok(response, catalog.storeOrders(id, parseDate(request.getParameter("fecha"))));
                return;
            }
            throw new ApiException(404, "Recurso no encontrado");
        } catch (Throwable error) { fail(response, error); }
    }

    @Override protected void doPost(HttpServletRequest request, HttpServletResponse response) throws IOException {
        try {
            Access.operator(request);
            JsonNode d = body(request);
            int id = catalog.saveStore(null, text(d,"nombre"), text(d,"ruc"), text(d,"contacto"),
                    text(d,"telefono"), text(d,"yape"), text(d,"direccion"), text(d,"ciclo_pago"),
                    bool(d,"activa",true), text(d,"observaciones"));
            created(response, Map.of("id", id));
        } catch (Throwable error) { fail(response,error); }
    }

    @Override protected void doPut(HttpServletRequest request, HttpServletResponse response) throws IOException {
        try {
            Access.operator(request);
            int id = Math.toIntExact(idFromPath(request.getPathInfo(),0));
            JsonNode d = body(request);
            catalog.saveStore(id, text(d,"nombre"), text(d,"ruc"), text(d,"contacto"), text(d,"telefono"),
                    text(d,"yape"), text(d,"direccion"), text(d,"ciclo_pago"), bool(d,"activa",true),
                    text(d,"observaciones"));
            success(response);
        } catch (Throwable error) { fail(response,error); }
    }

    @Override protected void doDelete(HttpServletRequest request, HttpServletResponse response) throws IOException {
        try {
            String[] path=pathParts(request.getPathInfo());
            int id=Math.toIntExact(idFromPath(request.getPathInfo(),0));
            if (path.length==2 && "permanente".equals(path[1])) {
                Access.admin(request); catalog.deleteStore(id);
            } else if (path.length==1) {
                Access.operator(request); catalog.disableStore(id);
            } else throw new ApiException(404,"Recurso no encontrado");
            success(response);
        } catch (Throwable error) { fail(response,error); }
    }

    private LocalDate parseDate(String value) {
        if (value==null || value.isBlank()) return null;
        try { return LocalDate.parse(value); } catch(Exception error) { throw new ApiException(400,"Fecha invalida"); }
    }
    private int valueOrMinusOne(Integer value) { return value==null ? -1 : value; }
}
