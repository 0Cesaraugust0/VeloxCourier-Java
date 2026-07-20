package pe.velox.courier.security;

import jakarta.inject.Inject;
import jakarta.servlet.Filter;
import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.ServletRequest;
import jakarta.servlet.ServletResponse;
import jakarta.servlet.annotation.WebFilter;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.util.Map;
import pe.velox.courier.web.JsonCodec;

@WebFilter(urlPatterns = "/api/*", asyncSupported = true)
public class AuthenticationFilter implements Filter {
    public static final String USER_ATTRIBUTE = "velox.authenticatedUser";

    @Inject
    TokenService tokens;

    @Inject
    JsonCodec json;

    @Override
    public void doFilter(ServletRequest request, ServletResponse response, FilterChain chain)
            throws IOException, ServletException {
        HttpServletRequest httpRequest = (HttpServletRequest) request;
        HttpServletResponse httpResponse = (HttpServletResponse) response;
        String path = httpRequest.getRequestURI().substring(httpRequest.getContextPath().length());
        if (isPublic(path)) {
            chain.doFilter(request, response);
            return;
        }

        String authorization = httpRequest.getHeader("Authorization");
        String token = authorization != null && authorization.startsWith("Bearer ")
                ? authorization.substring(7) : null;
        AuthenticatedUser user = tokens.verify(token);
        if (user == null) {
            httpResponse.setStatus(HttpServletResponse.SC_UNAUTHORIZED);
            httpResponse.setCharacterEncoding(StandardCharsets.UTF_8.name());
            httpResponse.setContentType("application/json");
            httpResponse.getWriter().write(json.write(Map.of(
                    "error", "Sesion vencida. Inicia sesion nuevamente.")));
            return;
        }
        httpRequest.setAttribute(USER_ATTRIBUTE, user);
        chain.doFilter(request, response);
    }

    private boolean isPublic(String path) {
        return path.equals("/api/auth/login")
                || path.equals("/api/ping")
                || path.equals("/api/metrics")
                || path.startsWith("/api/health/");
    }
}
