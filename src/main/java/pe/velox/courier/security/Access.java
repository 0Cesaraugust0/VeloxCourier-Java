package pe.velox.courier.security;

import jakarta.servlet.http.HttpServletRequest;
import pe.velox.courier.web.ApiException;

public final class Access {
    private Access() { }

    public static AuthenticatedUser user(HttpServletRequest request) {
        Object value = request.getAttribute(AuthenticationFilter.USER_ATTRIBUTE);
        if (value instanceof AuthenticatedUser user) return user;
        throw new ApiException(401, "Sesion vencida. Inicia sesion nuevamente.");
    }

    public static AuthenticatedUser office(HttpServletRequest request) {
        AuthenticatedUser user = user(request);
        if (!user.isOffice()) throw new ApiException(403, "Esta seccion es exclusiva para administracion y oficina.");
        return user;
    }

    public static AuthenticatedUser operator(HttpServletRequest request) {
        AuthenticatedUser user = user(request);
        if (!user.canWriteOperations()) throw new ApiException(403, "No tienes permiso para modificar esta informacion.");
        return user;
    }

    public static AuthenticatedUser admin(HttpServletRequest request) {
        AuthenticatedUser user = user(request);
        if (!user.isAdmin()) throw new ApiException(403, "Esta operacion requiere el rol administrador.");
        return user;
    }
}
