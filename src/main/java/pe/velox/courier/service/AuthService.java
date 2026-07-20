package pe.velox.courier.service;

import jakarta.ejb.Stateless;
import jakarta.persistence.EntityManager;
import jakarta.persistence.PersistenceContext;
import java.time.LocalDateTime;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import pe.velox.courier.domain.UserAccount;
import pe.velox.courier.persistence.SqlRows;
import pe.velox.courier.security.PasswordService;
import pe.velox.courier.web.ApiException;

@Stateless
public class AuthService {
    private static final Set<String> ROLES = Set.of("admin", "operador", "visor", "motorizado", "tienda");

    @PersistenceContext(unitName = "VeloxPU")
    EntityManager entityManager;

    @jakarta.inject.Inject
    PasswordService passwords;

    public UserAccount authenticate(String email, String password) {
        if (email == null || password == null || !passwords.isStrong(password)) return null;
        List<UserAccount> matches = entityManager.createQuery(
                        "select u from UserAccount u where lower(u.email) = :email", UserAccount.class)
                .setParameter("email", email.trim().toLowerCase(Locale.ROOT))
                .setMaxResults(1)
                .getResultList();
        if (matches.isEmpty()) return null;
        UserAccount account = matches.get(0);
        if (!account.isActivo() || !passwords.verify(password, account.getPasswordHash())) return null;
        account.setUltimoAcceso(LocalDateTime.now());
        return account;
    }

    public List<Map<String, Object>> listUsers() {
        return SqlRows.list(entityManager.createNativeQuery("""
                SELECT u.id, u.nombre, u.email, u.rol, u.activo,
                       CONVERT(varchar,u.ultimo_acceso,20), u.id_motorizado,
                       m.nombre, u.id_tienda, t.nombre
                FROM usuarios u
                LEFT JOIN motorizados m ON m.id = u.id_motorizado
                LEFT JOIN tiendas t ON t.id = u.id_tienda
                ORDER BY u.rol, u.nombre
                """), "id", "nombre", "email", "rol", "activo", "ultimo_acceso",
                "id_motorizado", "motorizado_nombre", "id_tienda", "tienda_nombre");
    }

    public List<Map<String, Object>> freeCouriers() {
        return SqlRows.list(entityManager.createNativeQuery("""
                SELECT m.id, m.nombre FROM motorizados m
                WHERE m.activo = 1
                  AND NOT EXISTS (SELECT 1 FROM usuarios u WHERE u.id_motorizado = m.id)
                ORDER BY m.nombre
                """), "id", "nombre");
    }

    public int create(String nombre, String email, String password, String rol,
                      Integer idMotorizado, Integer idTienda) {
        requireText(nombre, "El nombre es obligatorio");
        requireText(email, "El correo es obligatorio");
        requireText(rol, "El rol es obligatorio");
        String normalizedEmail = email.trim().toLowerCase(Locale.ROOT);
        if (!normalizedEmail.matches("^[^\\s@]+@velox\\.pe$")) {
            throw new ApiException(400, "El correo debe tener el formato nombre@velox.pe");
        }
        if (!passwords.isStrong(password)) {
            throw new ApiException(400, "La contrasena debe tener entre 8 y 15 caracteres, con mayuscula, minuscula, numero y simbolo");
        }
        if (!ROLES.contains(rol)) throw new ApiException(400, "Rol no permitido");
        if ("motorizado".equals(rol) && idMotorizado == null) {
            throw new ApiException(400, "Debes vincular este usuario a un motorizado");
        }
        if ("tienda".equals(rol) && idTienda == null) {
            throw new ApiException(400, "Debes vincular este usuario a una tienda");
        }
        Long existing = entityManager.createQuery(
                        "select count(u) from UserAccount u where lower(u.email) = :email", Long.class)
                .setParameter("email", normalizedEmail).getSingleResult();
        if (existing > 0) throw new ApiException(400, "Ya existe un usuario con ese correo");
        if (idMotorizado != null) {
            Long linked = entityManager.createQuery(
                            "select count(u) from UserAccount u where u.idMotorizado = :id", Long.class)
                    .setParameter("id", idMotorizado).getSingleResult();
            if (linked > 0) throw new ApiException(400, "Ese motorizado ya tiene un usuario vinculado");
        }

        UserAccount account = new UserAccount();
        account.setNombre(nombre.trim());
        account.setEmail(normalizedEmail);
        account.setPasswordHash(passwords.hash(password));
        account.setRol(rol);
        account.setActivo(true);
        account.setIdMotorizado("motorizado".equals(rol) ? idMotorizado : null);
        account.setIdTienda("tienda".equals(rol) ? idTienda : null);
        entityManager.persist(account);
        entityManager.flush();
        return account.getId();
    }

    public void setActive(int id, boolean active) {
        UserAccount account = find(id);
        account.setActivo(active);
    }

    public void changePassword(int id, String password) {
        if (!passwords.isStrong(password)) {
            throw new ApiException(400, "La contrasena debe tener entre 8 y 15 caracteres, con mayuscula, minuscula, numero y simbolo");
        }
        find(id).setPasswordHash(passwords.hash(password));
    }

    public void delete(int id) {
        UserAccount account = find(id);
        if ("admin".equals(account.getRol())) {
            Long admins = entityManager.createQuery(
                    "select count(u) from UserAccount u where u.rol = 'admin' and u.activo = true", Long.class)
                    .getSingleResult();
            if (admins <= 1) throw new ApiException(400, "No puedes eliminar el unico administrador del sistema");
        }
        entityManager.remove(account);
    }

    public Map<String, Object> publicAccount(UserAccount account) {
        Map<String, Object> map = new LinkedHashMap<>();
        map.put("id", account.getId());
        map.put("nombre", account.getNombre());
        map.put("email", account.getEmail());
        map.put("rol", account.getRol());
        map.put("id_motorizado", account.getIdMotorizado());
        map.put("id_tienda", account.getIdTienda());
        return map;
    }

    private UserAccount find(int id) {
        UserAccount account = entityManager.find(UserAccount.class, id);
        if (account == null) throw new ApiException(404, "Usuario no encontrado");
        return account;
    }

    private void requireText(String value, String message) {
        if (value == null || value.isBlank()) throw new ApiException(400, message);
    }
}
