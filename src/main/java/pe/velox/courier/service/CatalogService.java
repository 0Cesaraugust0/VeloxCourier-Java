package pe.velox.courier.service;

import jakarta.ejb.Stateless;
import jakarta.persistence.EntityManager;
import jakarta.persistence.PersistenceContext;
import jakarta.persistence.Query;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;
import java.util.Map;
import pe.velox.courier.domain.Courier;
import pe.velox.courier.domain.District;
import pe.velox.courier.domain.Store;
import pe.velox.courier.persistence.SqlRows;
import pe.velox.courier.web.ApiException;

@Stateless
public class CatalogService {
    @PersistenceContext(unitName = "VeloxPU")
    EntityManager entityManager;

    public List<Map<String, Object>> listStores() {
        return SqlRows.list(entityManager.createNativeQuery("""
                SELECT id, nombre, ruc, contacto, telefono, yape, direccion,
                       ciclo_pago, activa, observaciones, CONVERT(varchar,creado_en,23)
                FROM tiendas ORDER BY nombre
                """), "id", "nombre", "ruc", "contacto", "telefono", "yape", "direccion",
                "ciclo_pago", "activa", "observaciones", "creado_en");
    }

    public List<Map<String, Object>> storeSummary(LocalDate date) {
        String dateJoin = date == null ? "" : " AND o.fecha = :fecha";
        Query query = entityManager.createNativeQuery("""
                SELECT t.id,
                       COUNT(o.id),
                       SUM(CASE WHEN o.estado='entregado' THEN 1 ELSE 0 END),
                       SUM(CASE WHEN o.estado='no-entregado' THEN 1 ELSE 0 END),
                       SUM(CASE WHEN o.estado='reprogramado' THEN 1 ELSE 0 END),
                       SUM(CASE WHEN o.estado='ausente' THEN 1 ELSE 0 END),
                       SUM(CASE WHEN o.estado IN ('entregado','ausente')
                                 AND (o.delivery_base+o.monto_adicional)>o.monto_cobrado
                                THEN (o.delivery_base+o.monto_adicional)-o.monto_cobrado ELSE 0 END),
                       SUM(CASE WHEN o.estado IN ('entregado','ausente')
                                 AND o.monto_cobrado>(o.delivery_base+o.monto_adicional)
                                THEN o.monto_cobrado-(o.delivery_base+o.monto_adicional) ELSE 0 END)
                FROM tiendas t LEFT JOIN ordenes o ON o.id_tienda=t.id
                """ + dateJoin + " GROUP BY t.id");
        if (date != null) query.setParameter("fecha", date);
        return SqlRows.list(query, "id_tienda", "total", "entregados", "no_entregados",
                "reprogramados", "ausentes", "por_cobrar", "por_devolver");
    }

    public int saveStore(Integer id, String nombre, String ruc, String contacto, String telefono,
                         String yape, String direccion, String ciclo, boolean activa, String observaciones) {
        requireText(nombre, "El nombre de la tienda es obligatorio");
        validateDigits(ruc, 11, "El RUC debe tener 11 digitos", true);
        validatePhone(telefono);
        Store store = id == null ? new Store() : findStore(id);
        store.setNombre(nombre.trim());
        store.setRuc(empty(ruc));
        store.setContacto(empty(contacto));
        store.setTelefono(empty(telefono));
        store.setYape(yape == null || yape.isBlank() ? empty(telefono) : yape.trim());
        store.setDireccion(empty(direccion));
        store.setCicloPago(ciclo == null || ciclo.isBlank() ? "semanal" : ciclo);
        store.setActiva(activa);
        store.setObservaciones(empty(observaciones));
        if (id == null) entityManager.persist(store);
        entityManager.flush();
        return store.getId();
    }

    public void disableStore(int id) { findStore(id).setActiva(false); }

    public void deleteStore(int id) {
        long orders = count("SELECT COUNT(*) FROM ordenes WHERE id_tienda=:id", id);
        if (orders > 0) throw new ApiException(400,
                "No se puede eliminar: esta tienda tiene " + orders + " orden(es). Usa desactivar");
        long users = count("SELECT COUNT(*) FROM usuarios WHERE id_tienda=:id", id);
        if (users > 0) throw new ApiException(400,
                "No se puede eliminar: esta tienda tiene un usuario vinculado");
        entityManager.remove(findStore(id));
    }

    public List<Map<String, Object>> storeOrders(int id, LocalDate date) {
        String filter = date == null ? "" : " AND o.fecha=:fecha";
        Query query = entityManager.createNativeQuery("""
                SELECT o.id,o.codigo,CONVERT(varchar,o.fecha,23),d.nombre,m.nombre,o.dest_nombre,
                       o.estado,o.metodo_pago,o.delivery_total,o.monto_cobrado,o.monto_producto,
                       o.pago_moto_total,o.producto_especial
                FROM ordenes o JOIN distritos d ON d.id=o.id_distrito
                LEFT JOIN motorizados m ON m.id=o.id_motorizado
                WHERE o.id_tienda=:id
                """ + filter + " ORDER BY o.fecha DESC,o.id").setParameter("id", id);
        if (date != null) query.setParameter("fecha", date);
        return SqlRows.list(query, "id", "codigo", "fecha", "distrito", "motorizado", "dest_nombre",
                "estado", "metodo_pago", "delivery_total", "monto_cobrado", "monto_producto",
                "pago_moto_total", "producto_especial");
    }

    public List<Map<String, Object>> listCouriers() {
        return SqlRows.list(entityManager.createNativeQuery("""
                SELECT m.id,m.nombre,m.iniciales,m.telefono,m.yape,m.dni,m.placa,m.color_avatar,
                       m.activo,m.referencia,CONVERT(varchar,m.fecha_ingreso,23),z.nombre
                FROM motorizados m LEFT JOIN zonas z ON z.id=m.id_zona ORDER BY m.nombre
                """), "id", "nombre", "iniciales", "telefono", "yape", "dni", "placa",
                "color_avatar", "activo", "referencia", "fecha_ingreso", "zona");
    }

    public int saveCourier(Integer id, String nombre, String iniciales, String zona, String telefono,
                           String yape, String dni, String placa, String referencia, String color, boolean activo) {
        requireText(nombre, "El nombre del motorizado es obligatorio");
        validatePhone(telefono);
        validateDigits(dni, 8, "El DNI debe tener 8 digitos", true);
        Courier courier = id == null ? new Courier() : findCourier(id);
        courier.setNombre(nombre.trim());
        String generated = nombre.replaceAll("[^A-Za-z ]", "").trim();
        courier.setIniciales(iniciales == null || iniciales.isBlank()
                ? generated.substring(0, Math.min(2, generated.length())).toUpperCase() : iniciales.trim());
        courier.setIdZona(zoneId(zona));
        courier.setTelefono(empty(telefono));
        courier.setYape(yape == null || yape.isBlank() ? empty(telefono) : yape.trim());
        courier.setDni(empty(dni));
        courier.setPlaca(empty(placa));
        courier.setReferencia(empty(referencia));
        courier.setColorAvatar(color == null || color.isBlank() ? "av-blue" : color);
        courier.setActivo(activo);
        if (id == null) {
            courier.setFechaIngreso(LocalDate.now());
            entityManager.persist(courier);
        }
        entityManager.flush();
        return courier.getId();
    }

    public void disableCourier(int id) { findCourier(id).setActivo(false); }

    public void deleteCourier(int id) {
        long orders = count("SELECT COUNT(*) FROM ordenes WHERE id_motorizado=:id", id);
        if (orders > 0) throw new ApiException(400,
                "No se puede eliminar: este motorizado tiene " + orders + " orden(es). Usa desactivar");
        long users = count("SELECT COUNT(*) FROM usuarios WHERE id_motorizado=:id", id);
        if (users > 0) throw new ApiException(400,
                "No se puede eliminar: este motorizado tiene un usuario vinculado");
        entityManager.remove(findCourier(id));
    }

    public List<Map<String, Object>> courierOrders(int id, LocalDate date) {
        String filter = date == null ? "" : " AND o.fecha=:fecha";
        Query query = entityManager.createNativeQuery("""
                SELECT o.id,o.codigo,CONVERT(varchar,o.fecha,23),t.nombre,d.nombre,o.dest_nombre,
                       o.dest_telefono,o.dest_telefono_2,o.estado,o.metodo_pago,o.delivery_total,
                       o.monto_cobrado,o.monto_producto,o.pago_moto_total,o.monto_adicional,o.producto_especial
                FROM ordenes o JOIN tiendas t ON t.id=o.id_tienda JOIN distritos d ON d.id=o.id_distrito
                WHERE o.id_motorizado=:id
                """ + filter + " ORDER BY o.fecha DESC,o.id").setParameter("id", id);
        if (date != null) query.setParameter("fecha", date);
        return SqlRows.list(query, "id", "codigo", "fecha", "tienda", "distrito", "dest_nombre",
                "dest_telefono", "dest_telefono_2", "estado", "metodo_pago", "delivery_total",
                "monto_cobrado", "monto_producto", "pago_moto_total", "monto_adicional", "producto_especial");
    }

    public List<Map<String, Object>> rates() {
        return SqlRows.list(entityManager.createNativeQuery("""
                SELECT d.id,d.nombre,z.nombre,d.precio_delivery,d.pago_motorizado,d.activo
                FROM distritos d JOIN zonas z ON z.id=d.id_zona ORDER BY z.nombre,d.nombre
                """), "id", "distrito", "zona", "precio_delivery", "pago_motorizado", "activo");
    }

    public List<Map<String, Object>> zones() {
        return SqlRows.list(entityManager.createNativeQuery(
                "SELECT id,nombre FROM zonas WHERE activa=1 ORDER BY nombre"), "id", "nombre");
    }

    public int saveRate(Integer id, String districtName, String zoneName,
                        BigDecimal delivery, BigDecimal courierPayment) {
        requireText(districtName, "El distrito es obligatorio");
        Integer idZone = zoneId(zoneName);
        if (idZone == null) throw new ApiException(400, "Zona no encontrada: " + zoneName);
        District district = id == null ? new District() : findDistrict(id);
        district.setNombre(districtName.trim());
        district.setIdZona(idZone);
        district.setPrecioDelivery(nonNegative(delivery, "El precio delivery"));
        district.setPagoMotorizado(nonNegative(courierPayment, "El pago al motorizado"));
        if (id == null) entityManager.persist(district);
        entityManager.flush();
        return district.getId();
    }

    public void disableRate(int id) { findDistrict(id).setActivo(false); }

    public void deleteRate(int id) {
        long orders = count("SELECT COUNT(*) FROM ordenes WHERE id_distrito=:id", id);
        if (orders > 0) throw new ApiException(400,
                "No se puede eliminar: este distrito tiene " + orders + " orden(es). Usa desactivar");
        entityManager.remove(findDistrict(id));
    }

    private Store findStore(int id) {
        Store value = entityManager.find(Store.class, id);
        if (value == null) throw new ApiException(404, "Tienda no encontrada");
        return value;
    }

    private Courier findCourier(int id) {
        Courier value = entityManager.find(Courier.class, id);
        if (value == null) throw new ApiException(404, "Motorizado no encontrado");
        return value;
    }

    private District findDistrict(int id) {
        District value = entityManager.find(District.class, id);
        if (value == null) throw new ApiException(404, "Distrito no encontrado");
        return value;
    }

    private Integer zoneId(String name) {
        if (name == null || name.isBlank()) return null;
        List<?> ids = entityManager.createNativeQuery("SELECT id FROM zonas WHERE nombre=:name")
                .setParameter("name", name.trim()).setMaxResults(1).getResultList();
        return ids.isEmpty() ? null : ((Number) ids.get(0)).intValue();
    }

    private long count(String sql, int id) {
        return ((Number) entityManager.createNativeQuery(sql).setParameter("id", id).getSingleResult()).longValue();
    }

    private BigDecimal nonNegative(BigDecimal value, String label) {
        BigDecimal result = value == null ? BigDecimal.ZERO : value;
        if (result.signum() < 0) throw new ApiException(400, label + " no puede ser negativo");
        return result;
    }

    private void validatePhone(String value) {
        validateDigits(value, 9, "El telefono debe tener 9 digitos", true);
    }

    private void validateDigits(String value, int size, String message, boolean optional) {
        if ((value == null || value.isBlank()) && optional) return;
        if (value == null || !value.matches("\\d{" + size + "}")) throw new ApiException(400, message);
    }

    private void requireText(String value, String message) {
        if (value == null || value.isBlank()) throw new ApiException(400, message);
    }

    private String empty(String value) { return value == null ? "" : value.trim(); }
}
