package pe.velox.courier.service;

import jakarta.ejb.Stateless;
import jakarta.persistence.EntityManager;
import jakarta.persistence.PersistenceContext;
import jakarta.persistence.Query;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;
import java.util.Map;
import pe.velox.courier.domain.CourierPayment;
import pe.velox.courier.domain.StorePayment;
import pe.velox.courier.persistence.SqlRows;
import pe.velox.courier.web.ApiException;

@Stateless
public class CashService {
    @PersistenceContext(unitName = "VeloxPU")
    EntityManager entityManager;

    public List<Map<String, Object>> stores(LocalDate from, LocalDate to) {
        Filter filter = dateFilter(from, to, "o.fecha");
        Query query = entityManager.createNativeQuery("""
                SELECT t.id,t.nombre,t.ciclo_pago,CONVERT(varchar,o.fecha,23),
                       SUM(CASE WHEN o.estado IN ('entregado','ausente')
                                THEN o.delivery_base+o.monto_adicional ELSE 0 END),
                       SUM(CASE WHEN o.estado IN ('entregado','ausente') THEN o.monto_cobrado ELSE 0 END),
                       SUM(CASE WHEN o.estado IN ('entregado','ausente')
                                THEN o.delivery_base+o.monto_adicional ELSE 0 END)
                         - SUM(CASE WHEN o.estado IN ('entregado','ausente') THEN o.monto_cobrado ELSE 0 END),
                       ISNULL(cp.pagado,0),CONVERT(varchar,cp.fecha_pago,23)
                FROM ordenes o JOIN tiendas t ON t.id=o.id_tienda
                LEFT JOIN caja_pagos_tiendas cp ON cp.id_tienda=t.id AND cp.fecha_ciclo=o.fecha
                """ + filter.sql + """
                GROUP BY t.id,t.nombre,t.ciclo_pago,o.fecha,cp.pagado,cp.fecha_pago
                HAVING SUM(CASE WHEN o.estado IN ('entregado','ausente')
                                THEN o.delivery_base+o.monto_adicional ELSE 0 END)>0
                ORDER BY t.nombre,o.fecha DESC
                """);
        bindDates(query, filter, from, to);
        return SqlRows.list(query, "id", "tienda", "ciclo_pago", "fecha", "delivery_cobrable",
                "cobrado", "saldo_neto", "pagado", "fecha_pago");
    }

    public void payStore(int idStore, LocalDate date) {
        if (date == null) throw new ApiException(400, "La fecha es obligatoria");
        Object[] totals = (Object[]) entityManager.createNativeQuery("""
                SELECT
                  SUM(CASE WHEN estado IN ('entregado','ausente')
                            AND delivery_base+monto_adicional>monto_cobrado
                           THEN delivery_base+monto_adicional-monto_cobrado ELSE 0 END),
                  SUM(CASE WHEN estado IN ('entregado','ausente')
                            AND monto_cobrado>delivery_base+monto_adicional
                           THEN monto_cobrado-delivery_base-monto_adicional ELSE 0 END)
                FROM ordenes WHERE id_tienda=:id AND fecha=:fecha
                """).setParameter("id", idStore).setParameter("fecha", date).getSingleResult();
        List<StorePayment> existing = entityManager.createQuery("""
                select p from StorePayment p where p.idTienda=:id and p.fechaCiclo=:fecha
                """, StorePayment.class).setParameter("id", idStore).setParameter("fecha", date)
                .setMaxResults(1).getResultList();
        StorePayment payment = existing.isEmpty() ? new StorePayment() : existing.get(0);
        payment.setIdTienda(idStore);
        payment.setFechaCiclo(date);
        payment.setMontoCobrar(amount(totals[0]));
        payment.setMontoDevolver(amount(totals[1]));
        payment.setPagado(true);
        payment.setFechaPago(LocalDate.now());
        if (existing.isEmpty()) entityManager.persist(payment);
    }

    public List<Map<String, Object>> liquidity(LocalDate from, LocalDate to) {
        Filter filter = dateFilter(from, to, "o.fecha");
        Query query = entityManager.createNativeQuery("""
                SELECT CONVERT(varchar,o.fecha,23),COUNT(*),
                       SUM(CASE WHEN o.estado IN ('entregado','ausente')
                                THEN o.delivery_base+o.monto_adicional ELSE 0 END),
                       SUM(CASE WHEN o.estado IN ('entregado','ausente')
                                THEN o.pago_moto_base+o.pago_moto_adicional ELSE 0 END),
                       SUM(CASE WHEN o.estado IN ('entregado','ausente')
                                 AND o.monto_cobrado>o.delivery_base+o.monto_adicional
                                THEN o.monto_cobrado-o.delivery_base-o.monto_adicional ELSE 0 END),
                       SUM(CASE WHEN o.estado IN ('entregado','ausente')
                                THEN o.delivery_base+o.monto_adicional ELSE 0 END)
                         - SUM(CASE WHEN o.estado IN ('entregado','ausente')
                                    THEN o.pago_moto_base+o.pago_moto_adicional ELSE 0 END)
                         - SUM(CASE WHEN o.estado IN ('entregado','ausente')
                                     AND o.monto_cobrado>o.delivery_base+o.monto_adicional
                                    THEN o.monto_cobrado-o.delivery_base-o.monto_adicional ELSE 0 END)
                FROM ordenes o
                """ + filter.sql + " GROUP BY o.fecha ORDER BY o.fecha DESC");
        bindDates(query, filter, from, to);
        return SqlRows.list(query, "fecha", "pedidos", "bruto", "pago_motorizados", "devoluciones", "liquido_neto");
    }

    public List<Map<String, Object>> couriers() {
        return SqlRows.list(entityManager.createNativeQuery("""
                SELECT m.id,m.nombre,CONVERT(varchar,o.fecha,23),
                       SUM(CASE WHEN o.estado='entregado' THEN 1 ELSE 0 END),
                       SUM(CASE WHEN o.estado IN ('entregado','ausente')
                                THEN o.pago_moto_base+o.pago_moto_adicional ELSE 0 END),
                       SUM(CASE WHEN o.estado IN ('entregado','ausente') THEN o.monto_cobrado ELSE 0 END),
                       ISNULL(cm.pagado,0),CONVERT(varchar,cm.fecha_pago,23)
                FROM ordenes o JOIN motorizados m ON m.id=o.id_motorizado
                LEFT JOIN caja_pagos_motorizados cm
                       ON cm.id_motorizado=m.id AND cm.fecha_dia=o.fecha
                WHERE o.id_motorizado IS NOT NULL
                GROUP BY m.id,m.nombre,o.fecha,cm.pagado,cm.fecha_pago
                HAVING SUM(CASE WHEN o.estado IN ('entregado','ausente')
                                THEN o.pago_moto_base+o.pago_moto_adicional ELSE 0 END)>0
                    OR SUM(CASE WHEN o.estado IN ('entregado','ausente') THEN o.monto_cobrado ELSE 0 END)>0
                ORDER BY m.nombre,o.fecha DESC
                """), "id_motorizado", "motorizado", "fecha", "entregas", "pago_moto",
                "cobrado", "pagado", "fecha_pago");
    }

    public void payCourier(int idCourier, LocalDate date) {
        if (date == null) throw new ApiException(400, "La fecha es obligatoria");
        Object[] totals = (Object[]) entityManager.createNativeQuery("""
                SELECT SUM(CASE WHEN estado='entregado' THEN 1 ELSE 0 END),
                       SUM(CASE WHEN estado IN ('entregado','ausente')
                                THEN pago_moto_base+pago_moto_adicional ELSE 0 END),
                       SUM(CASE WHEN estado IN ('entregado','ausente') THEN monto_cobrado ELSE 0 END)
                FROM ordenes WHERE id_motorizado=:id AND fecha=:fecha
                """).setParameter("id", idCourier).setParameter("fecha", date).getSingleResult();
        List<CourierPayment> existing = entityManager.createQuery("""
                select p from CourierPayment p where p.idMotorizado=:id and p.fechaDia=:fecha
                """, CourierPayment.class).setParameter("id", idCourier).setParameter("fecha", date)
                .setMaxResults(1).getResultList();
        CourierPayment payment = existing.isEmpty() ? new CourierPayment() : existing.get(0);
        payment.setIdMotorizado(idCourier);
        payment.setFechaDia(date);
        payment.setTotalEntregas((int) SqlRows.number(totals[0]));
        payment.setMontoPagar(amount(totals[1]));
        payment.setMontoCobrado(amount(totals[2]));
        payment.setPagado(true);
        payment.setFechaPago(LocalDate.now());
        if (existing.isEmpty()) entityManager.persist(payment);
    }

    private BigDecimal amount(Object value) {
        return value instanceof BigDecimal decimal ? decimal
                : value instanceof Number number ? BigDecimal.valueOf(number.doubleValue()) : BigDecimal.ZERO;
    }

    private Filter dateFilter(LocalDate from, LocalDate to, String column) {
        if (from != null && to != null) return new Filter(" WHERE " + column + " BETWEEN :from AND :to", true, true);
        if (from != null) return new Filter(" WHERE " + column + ">=:from", true, false);
        if (to != null) return new Filter(" WHERE " + column + "<=:to", false, true);
        return new Filter("", false, false);
    }

    private void bindDates(Query query, Filter filter, LocalDate from, LocalDate to) {
        if (filter.from) query.setParameter("from", from);
        if (filter.to) query.setParameter("to", to);
    }

    private record Filter(String sql, boolean from, boolean to) { }
}
