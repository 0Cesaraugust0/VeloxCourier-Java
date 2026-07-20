package pe.velox.courier.service;

import com.fasterxml.jackson.databind.JsonNode;
import jakarta.ejb.Stateless;
import jakarta.persistence.EntityManager;
import jakarta.persistence.PersistenceContext;
import jakarta.persistence.Query;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Set;
import pe.velox.courier.domain.Order;
import pe.velox.courier.persistence.SqlRows;
import pe.velox.courier.security.AuthenticatedUser;
import pe.velox.courier.web.ApiException;

@Stateless
public class OrderService {
    private static final Set<String> STATES = Set.of(
            "entregado", "en-proceso", "no-entregado", "ausente", "reprogramado",
            "cancelado", "cambio", "devolucion", "recojo");
    private static final String ORDER_SELECT = """
            SELECT o.id,o.codigo,CONVERT(varchar,o.fecha,23),o.hora_asignacion,
                   t.nombre,ori.nombre,d.nombre,z.nombre,m.nombre,
                   o.dest_nombre,o.dest_telefono,o.dest_telefono_2,o.dest_direccion,
                   o.estado,o.metodo_pago,o.pago_velox,o.delivery_base,o.monto_adicional,
                   o.delivery_total,o.monto_cobrado,o.monto_producto,o.pago_moto_base,
                   o.pago_moto_adicional,o.pago_moto_total,o.producto_especial,
                   o.observaciones,o.reprogramado_de,o.id_tienda,o.id_motorizado
            FROM ordenes o
            JOIN tiendas t ON t.id=o.id_tienda
            JOIN origenes ori ON ori.id=o.id_origen
            JOIN distritos d ON d.id=o.id_distrito
            JOIN zonas z ON z.id=d.id_zona
            LEFT JOIN motorizados m ON m.id=o.id_motorizado
            """;
    private static final String[] ORDER_COLUMNS = {
            "id", "codigo", "fecha", "hora_asignacion", "tienda", "origen", "distrito", "zona",
            "motorizado", "dest_nombre", "dest_telefono", "dest_telefono_2", "dest_direccion",
            "estado", "metodo_pago", "pago_velox", "delivery_base", "monto_adicional",
            "delivery_total", "monto_cobrado", "monto_producto", "pago_moto_base",
            "pago_moto_adicional", "pago_moto_total", "producto_especial", "observaciones",
            "reprogramado_de", "id_tienda", "id_motorizado"
    };

    @PersistenceContext(unitName = "VeloxPU")
    EntityManager entityManager;

    public List<Map<String, Object>> list(LocalDate date, AuthenticatedUser user) {
        List<String> conditions = new ArrayList<>();
        if (date != null) conditions.add("o.fecha=:fecha");
        applyScope(conditions, user);
        String where = conditions.isEmpty() ? "" : " WHERE " + String.join(" AND ", conditions);
        Query query = entityManager.createNativeQuery(ORDER_SELECT + where + " ORDER BY o.fecha DESC,o.id DESC");
        if (date != null) query.setParameter("fecha", date);
        setScope(query, user);
        return SqlRows.list(query, ORDER_COLUMNS);
    }

    public Map<String, Object> get(long id, AuthenticatedUser user) {
        List<String> conditions = new ArrayList<>();
        conditions.add("o.id=:id");
        applyScope(conditions, user);
        Query query = entityManager.createNativeQuery(ORDER_SELECT + " WHERE " + String.join(" AND ", conditions))
                .setParameter("id", id);
        setScope(query, user);
        Map<String, Object> order = SqlRows.one(query, ORDER_COLUMNS);
        if (order == null) throw new ApiException(404, "Orden no encontrada");
        return order;
    }

    public Order create(JsonNode data) {
        String store = required(data, "tienda", "La tienda es obligatoria");
        String district = required(data, "distrito", "El distrito es obligatorio");
        LocalDate date = parseDate(required(data, "fecha", "La fecha es obligatoria"));
        String recipient = required(data, "dest", "El destinatario es obligatorio");
        String address = required(data, "direccion", "La direccion es obligatoria");
        validatePhone(text(data, "telefDest"), "telefono del destinatario", true);
        validatePhone(text(data, "telefDest2"), "telefono alternativo", true);

        Order order = new Order();
        order.setCodigo(nextCode());
        order.setFecha(date);
        order.setHoraAsignacion(text(data, "horaAsig"));
        order.setIdTienda(requiredNameId("tiendas", store, "Tienda no encontrada: "));
        order.setIdOrigen(requiredNameId("origenes", text(data, "origen", "GAMARRA"), "Origen no encontrado: "));
        order.setIdDistrito(requiredNameId("distritos", district, "Distrito no encontrado: "));
        order.setIdMotorizado(optionalNameId("motorizados", text(data, "motorizado")));
        order.setDestinatario(recipient);
        order.setTelefono(text(data, "telefDest", ""));
        order.setTelefono2(text(data, "telefDest2", ""));
        order.setDireccion(address);
        order.setEstado(validState(text(data, "estado", "en-proceso")));
        order.setMetodoPago(text(data, "metodoPago", ""));
        order.setPagoVelox(text(data, "pagoVelox", ""));
        order.setDeliveryBase(decimal(data, "delivery"));
        order.setMontoAdicional(decimal(data, "montoAdicional"));
        order.setMontoCobrado(decimal(data, "montoCobrado"));
        order.setMontoProducto(decimal(data, "montoProducto"));
        order.setPagoMotoBase(decimal(data, "pagoMotoBase"));
        order.setPagoMotoAdicional(decimal(data, "pagoMotoAdic"));
        order.setProductoEspecial(data.path("productoEspecial").asBoolean(false));
        order.setObservaciones(text(data, "obs", ""));
        order.setReprogramadoDe(longOrNull(data, "reprogramado_de"));
        entityManager.persist(order);
        entityManager.flush();
        return order;
    }

    public void updateAll(long id, JsonNode data) {
        Order order = find(id);
        String store = required(data, "tienda", "La tienda es obligatoria");
        String district = required(data, "distrito", "El distrito es obligatorio");
        validatePhone(text(data, "telefDest"), "telefono del destinatario", true);
        validatePhone(text(data, "telefDest2"), "telefono alternativo", true);
        order.setIdTienda(requiredNameId("tiendas", store, "Tienda no encontrada: "));
        order.setIdDistrito(requiredNameId("distritos", district, "Distrito no encontrado: "));
        order.setDestinatario(text(data, "dest", ""));
        order.setTelefono(text(data, "telefDest", ""));
        order.setTelefono2(text(data, "telefDest2", ""));
        order.setDireccion(text(data, "direccion", ""));
        order.setDeliveryBase(decimal(data, "delivery"));
        order.setMontoAdicional(decimal(data, "montoAdicional"));
        order.setMontoCobrado(decimal(data, "montoCobrado"));
        order.setMontoProducto(decimal(data, "montoProducto"));
        order.setPagoMotoBase(decimal(data, "pagoMotoBase"));
        order.setPagoMotoAdicional(decimal(data, "pagoMotoAdic"));
        order.setObservaciones(text(data, "obs", ""));
    }

    public void updateState(long id, String state, String paymentMethod, AuthenticatedUser user) {
        Order order = find(id);
        if ("motorizado".equals(user.rol())) {
            if (user.idMotorizado() == null || !user.idMotorizado().equals(order.getIdMotorizado())) {
                throw new ApiException(403, "Solo puedes actualizar pedidos asignados a tu cuenta");
            }
        } else if (!user.canWriteOperations()) {
            throw new ApiException(403, "No tienes permiso para actualizar pedidos");
        }
        order.setEstado(validState(state));
        order.setMetodoPago(paymentMethod == null ? "" : paymentMethod.trim());
    }

    public void updateContact(long id, String phone, String phone2) {
        validatePhone(phone, "telefono del destinatario", false);
        validatePhone(phone2, "telefono alternativo", true);
        Order order = find(id);
        order.setTelefono(phone.trim());
        order.setTelefono2(phone2 == null ? "" : phone2.trim());
    }

    public void assign(long id, String courierName) {
        Order order = find(id);
        order.setIdMotorizado(optionalNameId("motorizados", courierName));
    }

    private Order find(long id) {
        Order order = entityManager.find(Order.class, id);
        if (order == null) throw new ApiException(404, "Orden no encontrada");
        return order;
    }

    private String nextCode() {
        Object value = entityManager.createNativeQuery("""
                SELECT ISNULL(MAX(TRY_CAST(SUBSTRING(codigo,3,LEN(codigo)) AS INT)),1000)+1
                FROM ordenes WHERE codigo LIKE 'C-%'
                """).getSingleResult();
        return "C-" + ((Number) value).longValue();
    }

    private Integer requiredNameId(String table, String name, String prefix) {
        Integer id = optionalNameId(table, name);
        if (id == null) throw new ApiException(400, prefix + name);
        return id;
    }

    private Integer optionalNameId(String table, String name) {
        if (name == null || name.isBlank()) return null;
        if (!Set.of("tiendas", "origenes", "distritos", "motorizados").contains(table)) {
            throw new IllegalArgumentException("Tabla de catalogo no permitida");
        }
        List<?> values = entityManager.createNativeQuery("SELECT id FROM " + table + " WHERE nombre=:name")
                .setParameter("name", name.trim()).setMaxResults(1).getResultList();
        return values.isEmpty() ? null : ((Number) values.get(0)).intValue();
    }

    private void applyScope(List<String> conditions, AuthenticatedUser user) {
        if ("motorizado".equals(user.rol())) conditions.add("o.id_motorizado=:scopeCourier");
        else if ("tienda".equals(user.rol())) conditions.add("o.id_tienda=:scopeStore");
        else if (!user.isOffice()) conditions.add("1=0");
    }

    private void setScope(Query query, AuthenticatedUser user) {
        if ("motorizado".equals(user.rol())) {
            query.setParameter("scopeCourier", user.idMotorizado() == null ? -1 : user.idMotorizado());
        } else if ("tienda".equals(user.rol())) {
            query.setParameter("scopeStore", user.idTienda() == null ? -1 : user.idTienda());
        }
    }

    private String validState(String state) {
        if (state == null || !STATES.contains(state)) throw new ApiException(400, "Estado de pedido no permitido");
        return state;
    }

    private LocalDate parseDate(String value) {
        try { return LocalDate.parse(value); }
        catch (Exception error) { throw new ApiException(400, "La fecha debe usar el formato AAAA-MM-DD"); }
    }

    private String required(JsonNode data, String field, String message) {
        String value = text(data, field);
        if (value == null || value.isBlank()) throw new ApiException(400, message);
        return value;
    }

    private String text(JsonNode data, String field) {
        JsonNode value = data.get(field);
        return value == null || value.isNull() ? null : value.asText().trim();
    }

    private String text(JsonNode data, String field, String fallback) {
        String value = text(data, field);
        return value == null || value.isBlank() ? fallback : value;
    }

    private BigDecimal decimal(JsonNode data, String field) {
        JsonNode value = data.get(field);
        if (value == null || value.isNull() || value.asText().isBlank()) return BigDecimal.ZERO;
        try {
            BigDecimal result = new BigDecimal(value.asText());
            if (result.signum() < 0) throw new ApiException(400, "El campo " + field + " no puede ser negativo");
            return result;
        } catch (NumberFormatException error) {
            throw new ApiException(400, "El campo " + field + " debe ser numerico");
        }
    }

    private Long longOrNull(JsonNode data, String field) {
        JsonNode value = data.get(field);
        return value == null || value.isNull() || value.asText().isBlank() ? null : value.asLong();
    }

    private void validatePhone(String value, String field, boolean optional) {
        if ((value == null || value.isBlank()) && optional) return;
        if (value == null || !value.matches("\\d{9}")) {
            throw new ApiException(400, "El " + field + " debe tener 9 digitos");
        }
    }
}
