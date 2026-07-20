package pe.velox.courier.web;

import com.fasterxml.jackson.databind.JsonNode;
import jakarta.ejb.EJB;
import jakarta.inject.Inject;
import jakarta.servlet.annotation.WebServlet;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import java.io.IOException;
import java.util.LinkedHashMap;
import java.util.Map;
import pe.velox.courier.domain.UserAccount;
import pe.velox.courier.security.Access;
import pe.velox.courier.security.LoginRateLimiter;
import pe.velox.courier.security.TokenService;
import pe.velox.courier.service.AuthService;

@WebServlet(urlPatterns = "/api/auth/*")
public class AuthServlet extends ApiServlet {
    @EJB
    AuthService auth;

    @Inject
    TokenService tokens;

    @Inject
    LoginRateLimiter rateLimiter;

    @Override
    protected void doGet(HttpServletRequest request, HttpServletResponse response) throws IOException {
        try {
            var current = Access.user(request);
            String[] path = pathParts(request.getPathInfo());
            if (path.length == 1 && "session".equals(path[0])) {
                ok(response, Map.of("ok", true, "usuario", current.toPublicMap()));
            } else if (path.length == 1 && "usuarios".equals(path[0])) {
                var users = auth.listUsers();
                if (!current.isAdmin()) users = users.stream()
                        .filter(row -> ((Number) row.get("id")).intValue() == current.id()).toList();
                ok(response, users);
            } else if (path.length == 1 && "motorizados-libres".equals(path[0])) {
                Access.admin(request);
                ok(response, auth.freeCouriers());
            } else {
                throw new ApiException(404, "Recurso no encontrado");
            }
        } catch (Throwable error) {
            fail(response, error);
        }
    }

    @Override
    protected void doPost(HttpServletRequest request, HttpServletResponse response) throws IOException {
        try {
            String[] path = pathParts(request.getPathInfo());
            if (path.length == 1 && "login".equals(path[0])) {
                login(request, response);
                return;
            }
            Access.admin(request);
            if (path.length == 1 && "usuarios".equals(path[0])) {
                JsonNode data = body(request);
                int id = auth.create(text(data, "nombre"), text(data, "email"), text(data, "password"),
                        text(data, "rol"), integer(data, "id_motorizado"), integer(data, "id_tienda"));
                created(response, Map.of("ok", true, "id", id));
                return;
            }
            throw new ApiException(404, "Recurso no encontrado");
        } catch (Throwable error) {
            fail(response, error);
        }
    }

    @Override
    protected void doPatch(HttpServletRequest request, HttpServletResponse response) throws IOException {
        try {
            var current = Access.user(request);
            String[] path = pathParts(request.getPathInfo());
            if (path.length != 3 || !"usuarios".equals(path[0])) {
                throw new ApiException(404, "Recurso no encontrado");
            }
            int id = Math.toIntExact(idFromPath(request.getPathInfo(), 1));
            JsonNode data = body(request);
            if ("estado".equals(path[2])) {
                Access.admin(request);
                auth.setActive(id, bool(data, "activo", false));
            } else if ("password".equals(path[2])) {
                if (!current.isAdmin() && current.id() != id) {
                    throw new ApiException(403, "Solo puedes cambiar la contrasena de tu propia cuenta");
                }
                auth.changePassword(id, text(data, "password"));
            }
            else throw new ApiException(404, "Recurso no encontrado");
            success(response);
        } catch (Throwable error) {
            fail(response, error);
        }
    }

    @Override
    protected void doDelete(HttpServletRequest request, HttpServletResponse response) throws IOException {
        try {
            Access.admin(request);
            String[] path = pathParts(request.getPathInfo());
            if (path.length != 3 || !"usuarios".equals(path[0]) || !"permanente".equals(path[2])) {
                throw new ApiException(404, "Recurso no encontrado");
            }
            auth.delete(Math.toIntExact(idFromPath(request.getPathInfo(), 1)));
            success(response);
        } catch (Throwable error) {
            fail(response, error);
        }
    }

    private void login(HttpServletRequest request, HttpServletResponse response) throws IOException {
        JsonNode data = body(request);
        String email = text(data, "email");
        String password = text(data, "password");
        if (email == null || password == null) throw new ApiException(400, "Correo y contrasena son obligatorios");
        String key = request.getRemoteAddr();
        long retryAfter = rateLimiter.registerAndGetRetryAfter(key);
        if (retryAfter > 0) {
            response.setHeader("Retry-After", Long.toString(retryAfter));
            send(response, 429, Map.of("ok", false, "error", "Demasiados intentos. Intenta nuevamente mas tarde."));
            return;
        }
        UserAccount account = auth.authenticate(email, password);
        if (account == null) {
            send(response, 401, Map.of("ok", false, "error", "Usuario o contrasena incorrectos"));
            return;
        }
        rateLimiter.clear(key);
        Map<String, Object> result = new LinkedHashMap<>();
        result.put("ok", true);
        result.put("usuario", auth.publicAccount(account));
        result.put("token", tokens.create(account));
        ok(response, result);
    }
}
