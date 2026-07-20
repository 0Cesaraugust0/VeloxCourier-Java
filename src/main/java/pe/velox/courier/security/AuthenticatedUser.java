package pe.velox.courier.security;

import java.util.Map;

public record AuthenticatedUser(
        int id,
        String nombre,
        String email,
        String rol,
        Integer idMotorizado,
        Integer idTienda,
        long expiresAt
) {
    public boolean isOffice() {
        return "admin".equals(rol) || "operador".equals(rol) || "visor".equals(rol);
    }

    public boolean canWriteOperations() {
        return "admin".equals(rol) || "operador".equals(rol);
    }

    public boolean isAdmin() {
        return "admin".equals(rol);
    }

    public Map<String, Object> toPublicMap() {
        return Map.ofEntries(
                Map.entry("id", id),
                Map.entry("nombre", nombre),
                Map.entry("email", email),
                Map.entry("rol", rol),
                Map.entry("id_motorizado", idMotorizado == null ? 0 : idMotorizado),
                Map.entry("id_tienda", idTienda == null ? 0 : idTienda)
        );
    }
}
