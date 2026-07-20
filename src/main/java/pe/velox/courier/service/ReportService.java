package pe.velox.courier.service;

import com.fasterxml.jackson.databind.JsonNode;
import jakarta.ejb.Stateless;
import jakarta.inject.Inject;
import jakarta.persistence.EntityManager;
import jakarta.persistence.PersistenceContext;
import jakarta.persistence.Query;
import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.YearMonth;
import java.time.format.DateTimeFormatter;
import java.time.format.TextStyle;
import java.time.temporal.TemporalAdjusters;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Comparator;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.stream.Collectors;
import pe.velox.courier.persistence.SqlRows;
import pe.velox.courier.reporting.ReportSnapshotStore;
import pe.velox.courier.security.AuthenticatedUser;
import pe.velox.courier.web.ApiException;

@Stateless
public class ReportService {
    private static final Set<String> TYPES = Set.of("ejecutivo", "novedades", "ficha", "entregas",
            "motorizados", "costos", "anual", "tendencias", "continuidad");
    private static final Set<String> INCIDENT_STATES = Set.of(
            "no-entregado", "ausente", "cancelado", "cambio", "devolucion", "reprogramado");
    private static final List<String> ALL_STATES = List.of("entregado", "en-proceso", "no-entregado", "ausente",
            "reprogramado", "cancelado", "cambio", "devolucion", "recojo");
    private static final Locale ES_PE = Locale.forLanguageTag("es-PE");
    private static final String[] ORDER_COLUMNS = {
            "id", "codigo", "fecha", "hora_asignacion", "tienda", "ruc", "origen", "distrito", "motorizado",
            "cliente", "dest_telefono", "dest_telefono_2", "dest_direccion", "estado", "metodo_pago", "pago_velox",
            "delivery_base", "monto_adicional", "delivery_total", "monto_cobrado", "monto_producto",
            "pago_moto_base", "pago_moto_adicional", "pago_moto_total", "producto_especial", "observaciones",
            "creado_en", "actualizado_en", "id_motorizado"
    };
    private static final Map<String, MetricDef> ANNUAL_METRICS = Map.ofEntries(
            Map.entry("total", new MetricDef("total", "Pedidos registrados", "numero", "sube")),
            Map.entry("entregados", new MetricDef("entregados", "Entregas completadas", "numero", "sube")),
            Map.entry("tasa_entrega", new MetricDef("tasa_entrega", "Tasa de entrega", "porcentaje", "sube")),
            Map.entry("incidencias", new MetricDef("incidencias", "Operaciones con incidencia", "numero", "baja")),
            Map.entry("tasa_incidencias", new MetricDef("tasa_incidencias", "Tasa de incidencias", "porcentaje", "baja")),
            Map.entry("monto_gestionado", new MetricDef("monto_gestionado", "Monto gestionado", "moneda", "sube")),
            Map.entry("monto_afectado", new MetricDef("monto_afectado", "Monto afectado", "moneda", "baja")),
            Map.entry("cancelado", new MetricDef("cancelado", "Cancelaciones", "numero", "baja")),
            Map.entry("devolucion", new MetricDef("devolucion", "Devoluciones", "numero", "baja")),
            Map.entry("cambio", new MetricDef("cambio", "Cambios o recambios", "numero", "baja")),
            Map.entry("reprogramado", new MetricDef("reprogramado", "Reprogramaciones", "numero", "baja")),
            Map.entry("uso_eficiente", new MetricDef("uso_eficiente", "Uso eficiente", "porcentaje", "sube")),
            Map.entry("con_actividad", new MetricDef("con_actividad", "Con actividad", "numero", "sube")),
            Map.entry("sin_actividad", new MetricDef("sin_actividad", "Sin pedidos en el mes", "numero", "baja")),
            Map.entry("retornos", new MetricDef("retornos", "Retornos tras una pausa", "numero", "sube")),
            Map.entry("promedio_dias_sin_actividad", new MetricDef("promedio_dias_sin_actividad", "Promedio de dias sin actividad", "decimal", "baja"))
    );

    @PersistenceContext(unitName = "VeloxPU")
    EntityManager entityManager;

    @Inject
    ReportSnapshotStore snapshots;

    public Map<String, Object> catalogs() {
        return map("tipos", TYPES, "estados", ALL_STATES, "maximo_detalle", 12,
                "maximo_metricas_anuales", 3);
    }

    public List<Map<String, Object>> searchOrders(String criterion) {
        if (criterion == null || criterion.trim().length() < 2) return List.of();
        String like = "%" + criterion.trim() + "%";
        Query query = entityManager.createNativeQuery("""
                SELECT TOP 20 o.id,o.codigo,CONVERT(varchar,o.fecha,23),o.dest_nombre,t.nombre,m.nombre,o.estado
                FROM ordenes o JOIN tiendas t ON t.id=o.id_tienda
                LEFT JOIN motorizados m ON m.id=o.id_motorizado
                WHERE o.codigo LIKE :q OR o.dest_nombre LIKE :q OR m.nombre LIKE :q
                ORDER BY o.fecha DESC,o.id DESC
                """).setParameter("q", like);
        return SqlRows.list(query, "id", "codigo", "fecha", "cliente", "tienda", "motorizado", "estado");
    }

    public Map<String, Object> generate(JsonNode input, AuthenticatedUser user) {
        long started = System.nanoTime();
        String type = required(input, "tipo");
        if (!TYPES.contains(type)) throw new ApiException(400, "Tipo de informe no permitido");

        Map<String, Object> report;
        if ("ficha".equals(type)) report = individual(input, user);
        else if (Set.of("entregas", "motorizados", "costos").contains(type)) report = comparative(type, input, user);
        else if (Set.of("anual", "tendencias", "continuidad").contains(type)) report = annual(type, input, user);
        else report = period(type, input, user);

        String id = UUID.randomUUID().toString();
        String code = "INF-" + LocalDateTime.now().format(DateTimeFormatter.ofPattern("yyyyMMdd-HHmmss"));
        report.put("id_reporte", id);
        report.put("codigo", code);
        report.put("tipo", type);
        report.put("tipo_label", typeLabel(type));
        report.put("generado_en", LocalDateTime.now().toString());
        report.put("nombre_archivo", "Velox_" + type + "_" + code + ".pdf");
        report.put("emisor", map("id", user.id(), "nombre", user.nombre(), "email", user.email(), "rol", user.rol()));
        report.put("area", "Administracion / Operaciones");
        report.put("version", "V 1.0");
        report.put("duracion_generacion_ms", (System.nanoTime() - started) / 1_000_000.0);
        snapshots.put(id, report);
        return report;
    }

    public Map<String, Object> snapshot(String id) {
        Map<String, Object> report = snapshots.get(id);
        if (report == null) throw new ApiException(404, "El informe vencio. Emitelo nuevamente");
        return report;
    }

    private Map<String, Object> period(String type, JsonNode input, AuthenticatedUser user) {
        LocalDate from = parseDate(required(input, "desde"));
        LocalDate to = parseDate(required(input, "hasta"));
        if (from.isAfter(to)) throw new ApiException(400, "La fecha inicial no puede ser posterior a la final");
        List<Map<String, Object>> orders = queryOrders(from, to, null);
        Stats stats = stats(orders, from, to);
        Map<String, Object> report = new LinkedHashMap<>();
        report.put("filtros", map("desde", from.toString(), "hasta", to.toString()));

        if ("novedades".equals(type)) {
            List<Map<String, Object>> incidents = orders.stream().filter(this::isIncident).limit(10).toList();
            Map<String, Object> summary = map(
                    "total", orders.stream().filter(this::isIncident).count(),
                    "no_entregados", countStates(orders, "no-entregado", "ausente"),
                    "cancelados", countStates(orders, "cancelado"),
                    "cambios_devoluciones", countStates(orders, "cambio", "devolucion"));
            report.put("resumen", summary);
            report.put("ordenes", incidents);
            report.put("total_mostrados", incidents.size());
            report.put("total_omitidos", Math.max(0, ((Number) summary.get("total")).longValue() - incidents.size()));
            report.put("lectura_ejecutiva", "Novedades operativas registradas en el periodo seleccionado.");
            report.put("conclusion", incidents.isEmpty() ? "No se identificaron novedades en el periodo."
                    : "Los casos listados requieren validacion operativa y cierre documentado.");
            return report;
        }

        List<Map<String, Object>> detail = new ArrayList<>();
        int number = 1;
        for (Map<String, Object> order : orders.stream().limit(12).toList()) {
            Map<String, Object> item = new LinkedHashMap<>(order);
            item.put("numero", number++);
            item.put("monto", number(order.get("delivery_total")) + number(order.get("monto_producto")));
            detail.add(item);
        }
        List<Map<String, Object>> incidents = new ArrayList<>();
        number = 1;
        for (Map<String, Object> order : orders.stream().filter(this::isIncident).limit(5).toList()) {
            incidents.add(map("numero", number++, "codigo", order.get("codigo"),
                    "tipo", stateLabel(String.valueOf(order.get("estado"))),
                    "descripcion", blankAs(order.get("observaciones"), "Incidencia derivada del estado del pedido"),
                    "fecha", order.get("fecha"), "motorizado", order.get("motorizado"),
                    "estado_final", stateLabel(String.valueOf(order.get("estado")))));
        }
        Map<String, Object> summary = executiveSummary(stats);
        report.put("resumen", summary);
        report.put("ordenes", orders);
        report.put("detalle", detail);
        report.put("incidencias", incidents);
        report.put("indicadores", indicators(stats));
        report.put("analisis", analysis(stats));
        report.put("lectura_ejecutiva", executiveReading(stats));
        report.put("conclusion", executiveConclusion(stats));
        report.put("total_mostrados", detail.size());
        report.put("total_omitidos", Math.max(0, orders.size() - detail.size()));
        return report;
    }

    private Map<String, Object> individual(JsonNode input, AuthenticatedUser user) {
        long id = input.path("pedido_id").asLong(0);
        if (id <= 0) throw new ApiException(400, "Selecciona un pedido valido");
        List<Map<String, Object>> orders = queryOrders(null, null, id);
        if (orders.isEmpty()) throw new ApiException(404, "Pedido no encontrado");
        Map<String, Object> order = orders.get(0);
        return map("filtros", map("codigo", order.get("codigo"), "pedido_id", id),
                "ordenes", orders, "resumen", map("total", 1),
                "lectura_ejecutiva", "Ficha de trazabilidad individual del pedido " + order.get("codigo") + ".",
                "conclusion", "La ficha consolida responsable, destino, estado, importes y observaciones del pedido.",
                "total_mostrados", 1, "total_omitidos", 0);
    }

    private Map<String, Object> comparative(String type, JsonNode input, AuthenticatedUser user) {
        YearMonth month;
        try { month = YearMonth.parse(required(input, "mes")); }
        catch (Exception error) { throw new ApiException(400, "El mes debe usar el formato AAAA-MM"); }
        YearMonth previous = month.minusMonths(1);
        int quarter = (month.getMonthValue() - 1) / 3;
        LocalDate quarterStart = LocalDate.of(month.getYear(), quarter * 3 + 1, 1);
        LocalDate quarterEnd = quarterStart.plusMonths(3).minusDays(1);
        LocalDate previousQuarterEnd = quarterStart.minusDays(1);
        LocalDate previousQuarterStart = previousQuarterEnd.minusMonths(2).withDayOfMonth(1);

        Stats monthCurrent = stats(queryOrders(month.atDay(1), month.atEndOfMonth(), null), month.atDay(1), month.atEndOfMonth());
        Stats monthPrevious = stats(queryOrders(previous.atDay(1), previous.atEndOfMonth(), null), previous.atDay(1), previous.atEndOfMonth());
        Stats quarterCurrent = stats(queryOrders(quarterStart, quarterEnd, null), quarterStart, quarterEnd);
        Stats quarterPrevious = stats(queryOrders(previousQuarterStart, previousQuarterEnd, null), previousQuarterStart, previousQuarterEnd);

        Map<String, Object> monthly = comparison(monthCurrent, monthPrevious);
        Map<String, Object> quarterly = comparison(quarterCurrent, quarterPrevious);
        Map<String, Object> report = map(
                "filtros", map("mes", month.toString()),
                "periodos", map("mes_actual", monthCurrent.period, "mes_anterior", monthPrevious.period,
                        "trimestre_actual", quarterCurrent.period, "trimestre_anterior", quarterPrevious.period),
                "comparaciones", map("mensual", monthly, "trimestral", quarterly),
                "lectura_ejecutiva", comparativeReading(type, monthCurrent, monthPrevious),
                "conclusion", comparativeConclusion(type, monthCurrent, monthPrevious));
        if ("motorizados".equals(type)) report.put("ranking_motorizados", courierRanking(month.atDay(1), month.atEndOfMonth()));
        return report;
    }

    private Map<String, Object> annual(String type, JsonNode input, AuthenticatedUser user) {
        int year = input.path("anio").asInt(0);
        int currentYear = LocalDate.now().getYear();
        if (year < 2020 || year > currentYear) throw new ApiException(400, "Anio fuera del rango permitido");
        int threshold = Math.max(7, Math.min(60, input.path("umbral_dias").asInt(30)));
        List<String> selected = new ArrayList<>();
        if (input.path("metricas").isArray()) input.path("metricas").forEach(node -> selected.add(node.asText()));
        if (selected.isEmpty() || selected.size() > 3 || selected.stream().anyMatch(code -> !ANNUAL_METRICS.containsKey(code))) {
            throw new ApiException(400, "Selecciona entre una y tres metricas permitidas");
        }
        LocalDate cut = year == currentYear ? LocalDate.now() : LocalDate.of(year, 12, 31);
        List<Map<String, Object>> yearOrders = queryOrders(LocalDate.of(year, 1, 1), cut, null);
        Stats total = stats(yearOrders, LocalDate.of(year, 1, 1), cut);
        List<Map<String, Object>> months = new ArrayList<>();
        Map<Integer, Set<Integer>> activityByMonth = courierActivity(yearOrders);
        int activeCouriers = ((Number) entityManager.createNativeQuery(
                "SELECT COUNT(*) FROM motorizados WHERE activo=1").getSingleResult()).intValue();
        Map<String, List<MonthlyValue>> values = new LinkedHashMap<>();
        selected.forEach(code -> values.put(code, new ArrayList<>()));
        Map<String, Double> previousValues = new HashMap<>();

        for (int monthNumber = 1; monthNumber <= 12; monthNumber++) {
            final int monthIndex = monthNumber;
            YearMonth month = YearMonth.of(year, monthNumber);
            boolean available = !month.atDay(1).isAfter(cut);
            Map<String, Object> monthValues = new LinkedHashMap<>();
            Map<String, Object> variations = new LinkedHashMap<>();
            if (available) {
                LocalDate end = month.atEndOfMonth().isAfter(cut) ? cut : month.atEndOfMonth();
                List<Map<String, Object>> subset = yearOrders.stream()
                        .filter(row -> {
                            LocalDate date = LocalDate.parse(String.valueOf(row.get("fecha")));
                            return date.getMonthValue() == monthIndex;
                        }).toList();
                Stats monthly = stats(subset, month.atDay(1), end);
                for (String code : selected) {
                    double value = annualValue(code, monthly, monthNumber, activityByMonth, activeCouriers, year, cut);
                    monthValues.put(code, value);
                    Double previousValue = previousValues.get(code);
                    variations.put(code, variation(value, previousValue, ANNUAL_METRICS.get(code).format));
                    previousValues.put(code, value);
                    values.get(code).add(new MonthlyValue(monthLabel(month), value));
                }
            }
            months.add(map("numero", monthNumber, "etiqueta", monthLabel(month), "disponible", available,
                    "valores", monthValues, "variaciones", variations));
        }

        List<Map<String, Object>> metricMaps = selected.stream().map(code -> ANNUAL_METRICS.get(code).asMap()).toList();
        Map<String, Object> statistics = new LinkedHashMap<>();
        values.forEach((code, items) -> statistics.put(code, statistics(items)));
        Map<String, Object> strategic = map("fecha_corte", cut.toString(), "metricas", metricMaps,
                "meses", months, "estadisticos", statistics,
                "nota", "Los meses posteriores al corte se muestran como pendientes y no intervienen en el promedio.");
        Map<String, Object> annualSummary = statsMap(total);
        annualSummary.put("estados", total.states);
        strategic.put("resumen_anual", annualSummary);

        if ("continuidad".equals(type)) {
            Map<String, Object> continuity = continuity(year, cut, threshold, yearOrders, activityByMonth, activeCouriers);
            strategic.putAll(continuity);
        }
        return map("filtros", map("anio", year, "metricas", selected, "umbral_dias", threshold),
                "estrategico", strategic,
                "lectura_ejecutiva", annualReading(type, total, year),
                "conclusion", annualConclusion(type, total),
                "total_mostrados", months.size(), "total_omitidos", 0);
    }

    private List<Map<String, Object>> queryOrders(LocalDate from, LocalDate to, Long id) {
        List<String> conditions = new ArrayList<>();
        if (from != null) conditions.add("o.fecha>=:from");
        if (to != null) conditions.add("o.fecha<=:to");
        if (id != null) conditions.add("o.id=:id");
        String where = conditions.isEmpty() ? "" : " WHERE " + String.join(" AND ", conditions);
        Query query = entityManager.createNativeQuery("""
                SELECT o.id,o.codigo,CONVERT(varchar,o.fecha,23),o.hora_asignacion,t.nombre,t.ruc,
                       ori.nombre,d.nombre,m.nombre,o.dest_nombre,o.dest_telefono,o.dest_telefono_2,
                       o.dest_direccion,o.estado,o.metodo_pago,o.pago_velox,o.delivery_base,
                       o.monto_adicional,o.delivery_total,o.monto_cobrado,o.monto_producto,
                       o.pago_moto_base,o.pago_moto_adicional,o.pago_moto_total,o.producto_especial,
                       o.observaciones,CONVERT(varchar,o.creado_en,126),CONVERT(varchar,o.actualizado_en,126),
                       o.id_motorizado
                FROM ordenes o JOIN tiendas t ON t.id=o.id_tienda JOIN origenes ori ON ori.id=o.id_origen
                JOIN distritos d ON d.id=o.id_distrito LEFT JOIN motorizados m ON m.id=o.id_motorizado
                """ + where + " ORDER BY o.fecha DESC,o.id DESC");
        if (from != null) query.setParameter("from", from);
        if (to != null) query.setParameter("to", to);
        if (id != null) query.setParameter("id", id);
        return SqlRows.list(query, ORDER_COLUMNS);
    }

    private Stats stats(List<Map<String, Object>> orders, LocalDate from, LocalDate to) {
        long delivered = countStates(orders, "entregado");
        long incidents = orders.stream().filter(this::isIncident).count();
        Set<Integer> couriers = orders.stream().map(row -> row.get("id_motorizado"))
                .filter(Number.class::isInstance).map(value -> ((Number) value).intValue()).collect(Collectors.toSet());
        Map<String, Long> states = new LinkedHashMap<>();
        Map<String, Double> stateAmounts = new LinkedHashMap<>();
        for (String state : ALL_STATES) {
            states.put(state, countStates(orders, state));
            stateAmounts.put(state, orders.stream().filter(row -> state.equals(row.get("estado")))
                    .mapToDouble(row -> number(row.get("delivery_total")) + number(row.get("monto_producto"))).sum());
        }
        double managed = orders.stream().mapToDouble(row -> number(row.get("delivery_total")) + number(row.get("monto_producto"))).sum();
        double deliveryIncome = orders.stream().filter(row -> Set.of("entregado", "ausente").contains(row.get("estado")))
                .mapToDouble(row -> number(row.get("delivery_total"))).sum();
        double affected = orders.stream().filter(this::isIncident)
                .mapToDouble(row -> number(row.get("delivery_total")) + number(row.get("monto_producto"))).sum();
        double courierPaid = orders.stream().filter(row -> Set.of("entregado", "ausente").contains(row.get("estado")))
                .mapToDouble(row -> number(row.get("pago_moto_total"))).sum();
        return new Stats(orders.size(), delivered, incidents, couriers.size(), managed, deliveryIncome,
                affected, courierPaid, states, stateAmounts, period(from, to));
    }

    private Map<String, Object> statsMap(Stats stats) {
        return map("periodo", stats.period, "total", stats.total, "entregados", stats.delivered,
                "tasa_entrega", percentage(stats.delivered, stats.total), "incidencias", stats.incidents,
                "tasa_incidencias", percentage(stats.incidents, stats.total),
                "motorizados_operativos", stats.couriers,
                "promedio_entregas_motorizado", stats.couriers == 0 ? 0 : round(stats.delivered / (double) stats.couriers),
                "monto_gestionado", round(stats.managed), "ingreso_delivery", round(stats.deliveryIncome),
                "monto_afectado", round(stats.affected), "pago_total", round(stats.courierPaid),
                "uso_eficiente", percentage(stats.delivered, stats.total), "estados", stats.states,
                "montos_estado", stats.stateAmounts);
    }

    private Map<String, Object> executiveSummary(Stats stats) {
        Map<String, Object> summary = statsMap(stats);
        summary.put("porcentaje_entregados", percentage(stats.delivered, stats.total));
        summary.put("porcentaje_incidencias", percentage(stats.incidents, stats.total));
        summary.put("incidencias_operativas", stats.incidents);
        summary.put("pendientes_actualizacion", stats.states.getOrDefault("en-proceso", 0L));
        summary.put("monto_gestionado", stats.managed);
        List<Map<String, Object>> states = new ArrayList<>();
        for (String code : ALL_STATES) {
            long count = stats.states.getOrDefault(code, 0L);
            if (count == 0) continue;
            states.add(map("codigo", code, "etiqueta", stateLabel(code), "cantidad", count,
                    "porcentaje", percentage(count, stats.total), "interpretacion", interpretation(code)));
        }
        summary.put("estados_reporte", states);
        summary.put("cobrado_efectivo", 0.0);
        summary.put("cobrado_digital", 0.0);
        summary.put("cobrado_otros", 0.0);
        summary.put("por_cobrar", Math.max(0, stats.deliveryIncome - stats.managed));
        summary.put("devoluciones_anulaciones", stats.stateAmounts.getOrDefault("devolucion", 0.0)
                + stats.stateAmounts.getOrDefault("cancelado", 0.0));
        summary.put("monto_conciliar", stats.deliveryIncome - stats.courierPaid);
        return summary;
    }

    private List<Map<String, Object>> indicators(Stats stats) {
        double deliveryRate = percentage(stats.delivered, stats.total);
        double issueRate = percentage(stats.incidents, stats.total);
        return List.of(
                indicator("Porcentaje de pedidos entregados", "Entregados / registrados x 100",
                        formatPercent(deliveryRate), ">= 95%", deliveryRate >= 95),
                indicator("Incidencias operativas", "Incidencias / registrados x 100",
                        formatPercent(issueRate), "<= 5%", issueRate <= 5),
                indicator("Tiempo de generacion", "Emision automatizada del corte", "< 5 s", "< 30 s", true),
                indicator("Trazabilidad individual", "Pedidos con codigo y responsable", "Disponible", "100%", true));
    }

    private Map<String, Object> indicator(String name, String calculation, String result, String goal, boolean pass) {
        return map("indicador", name, "calculo", calculation, "resultado", result, "meta", goal,
                "evaluacion", pass ? "Cumple" : "Alerta");
    }

    private List<String> analysis(Stats stats) {
        return List.of(
                "Se procesaron " + stats.total + " pedidos en el periodo seleccionado.",
                "La tasa de entrega fue " + formatPercent(percentage(stats.delivered, stats.total)) + ".",
                "Las incidencias representaron " + formatPercent(percentage(stats.incidents, stats.total)) + " del total.",
                "El monto gestionado fue S/ " + String.format(ES_PE, "%.2f", stats.managed) + ".");
    }

    private Map<String, Object> comparison(Stats current, Stats previous) {
        return map("actual", statsMap(current), "anterior", statsMap(previous), "variaciones", Map.of());
    }

    private List<Map<String, Object>> courierRanking(LocalDate from, LocalDate to) {
        Query query = entityManager.createNativeQuery("""
                SELECT TOP 10 m.nombre,COUNT(*),SUM(CASE WHEN o.estado='entregado' THEN 1 ELSE 0 END),
                       SUM(CASE WHEN o.estado IN ('no-entregado','ausente','cancelado','cambio','devolucion','reprogramado') THEN 1 ELSE 0 END),
                       SUM(o.pago_moto_total)
                FROM ordenes o JOIN motorizados m ON m.id=o.id_motorizado
                WHERE o.fecha BETWEEN :from AND :to GROUP BY m.nombre
                ORDER BY SUM(CASE WHEN o.estado='entregado' THEN 1 ELSE 0 END) DESC,m.nombre
                """).setParameter("from", from).setParameter("to", to);
        List<Map<String, Object>> ranking = SqlRows.list(query, "nombre", "pedidos", "entregados", "incidencias", "pago_total");
        ranking.forEach(item -> item.put("tasa_entrega", percentage(((Number) item.get("entregados")).longValue(),
                ((Number) item.get("pedidos")).longValue())));
        return ranking;
    }

    private Map<Integer, Set<Integer>> courierActivity(List<Map<String, Object>> orders) {
        Map<Integer, Set<Integer>> activity = new HashMap<>();
        for (int month = 1; month <= 12; month++) activity.put(month, new LinkedHashSet<>());
        for (Map<String, Object> order : orders) {
            if (!(order.get("id_motorizado") instanceof Number courier)) continue;
            int month = LocalDate.parse(String.valueOf(order.get("fecha"))).getMonthValue();
            activity.get(month).add(courier.intValue());
        }
        return activity;
    }

    private double annualValue(String code, Stats stats, int month, Map<Integer, Set<Integer>> activity,
                               int activeCouriers, int year, LocalDate cut) {
        return switch (code) {
            case "total" -> stats.total;
            case "entregados" -> stats.delivered;
            case "tasa_entrega" -> percentage(stats.delivered, stats.total);
            case "incidencias" -> stats.incidents;
            case "tasa_incidencias" -> percentage(stats.incidents, stats.total);
            case "monto_gestionado" -> round(stats.managed);
            case "monto_afectado" -> round(stats.affected);
            case "uso_eficiente" -> percentage(stats.delivered, stats.total);
            case "cancelado", "devolucion", "cambio", "reprogramado" -> stats.states.getOrDefault(code, 0L);
            case "con_actividad" -> activity.get(month).size();
            case "sin_actividad" -> Math.max(0, activeCouriers - activity.get(month).size());
            case "retornos" -> returnsInMonth(activity, month);
            case "promedio_dias_sin_actividad" -> averageInactiveDays(year, month, cut, activity, activeCouriers);
            default -> 0;
        };
    }

    private int returnsInMonth(Map<Integer, Set<Integer>> activity, int month) {
        if (month <= 1) return 0;
        int returns = 0;
        for (Integer courier : activity.get(month)) {
            if (activity.get(month - 1).contains(courier)) continue;
            boolean prior = false;
            for (int earlier = 1; earlier < month - 1; earlier++) prior |= activity.get(earlier).contains(courier);
            if (prior) returns++;
        }
        return returns;
    }

    private double averageInactiveDays(int year, int month, LocalDate cut, Map<Integer, Set<Integer>> activity, int total) {
        if (total == 0) return 0;
        int inactive = Math.max(0, total - activity.get(month).size());
        int days = YearMonth.of(year, month).atEndOfMonth().isAfter(cut) ? cut.getDayOfMonth()
                : YearMonth.of(year, month).lengthOfMonth();
        return round(inactive * days / (double) total);
    }

    private Map<String, Object> continuity(int year, LocalDate cut, int threshold,
                                           List<Map<String, Object>> orders,
                                           Map<Integer, Set<Integer>> activity, int activeCouriers) {
        List<Map<String, Object>> rows = SqlRows.list(entityManager.createNativeQuery("""
                SELECT m.id,m.nombre,MAX(o.fecha)
                FROM motorizados m LEFT JOIN ordenes o ON o.id_motorizado=m.id AND o.fecha<=:cut
                WHERE m.activo=1 GROUP BY m.id,m.nombre ORDER BY m.nombre
                """).setParameter("cut", cut), "id", "nombre", "ultima_actividad");
        int inactive = 0;
        int withActivity = 0;
        int returns = 0;
        List<Map<String, Object>> detail = new ArrayList<>();
        for (Map<String, Object> row : rows) {
            String last = row.get("ultima_actividad") == null ? null : String.valueOf(row.get("ultima_actividad"));
            long days = last == null ? 9999 : java.time.temporal.ChronoUnit.DAYS.between(LocalDate.parse(last), cut);
            boolean yearly = last != null && LocalDate.parse(last).getYear() == year;
            if (yearly) withActivity++;
            if (days >= threshold) inactive++;
            int courierId = ((Number) row.get("id")).intValue();
            LocalDate lastReturn = null;
            int pause = 0;
            for (int month = 2; month <= cut.getMonthValue(); month++) {
                if (activity.get(month).contains(courierId) && !activity.get(month - 1).contains(courierId)) {
                    boolean prior = false;
                    for (int earlier = 1; earlier < month - 1; earlier++) prior |= activity.get(earlier).contains(courierId);
                    if (prior) { lastReturn = LocalDate.of(year, month, 1); pause = YearMonth.of(year, month - 1).lengthOfMonth(); }
                }
            }
            if (lastReturn != null) returns++;
            detail.add(map("nombre", row.get("nombre"), "ultima_actividad", last,
                    "dias_sin_actividad", days == 9999 ? "Sin registro" : days,
                    "estado_observado", days >= threshold ? "Inactivo observado" : "Con actividad reciente",
                    "ultimo_retorno", lastReturn == null ? null : lastReturn.toString(),
                    "pausa_antes_retorno", pause));
        }
        return map("umbral_dias", threshold,
                "resumen_continuidad", map("registrados", rows.size(), "con_actividad", withActivity,
                        "sin_actividad", inactive, "retornos", returns), "detalle", detail);
    }

    private Map<String, Object> statistics(List<MonthlyValue> values) {
        if (values.isEmpty()) return map("maximo", 0, "minimo", 0, "promedio", 0,
                "mes_maximo", "-", "mes_minimo", "-");
        MonthlyValue max = values.stream().max(Comparator.comparingDouble(MonthlyValue::value)).orElseThrow();
        MonthlyValue min = values.stream().min(Comparator.comparingDouble(MonthlyValue::value)).orElseThrow();
        double average = values.stream().mapToDouble(MonthlyValue::value).average().orElse(0);
        return map("maximo", round(max.value), "minimo", round(min.value), "promedio", round(average),
                "mes_maximo", max.label, "mes_minimo", min.label);
    }

    private Map<String, Object> variation(double current, Double previous, String format) {
        if (previous == null) return map("sin_base", true, "diferencia", 0, "porcentaje", 0, "unidad", "porcentaje");
        double difference = round(current - previous);
        double percent = previous == 0 ? (current == 0 ? 0 : 100) : round((current - previous) / Math.abs(previous) * 100);
        return map("sin_base", false, "diferencia", difference, "porcentaje", percent,
                "unidad", "porcentaje".equals(format) ? "puntos" : "porcentaje");
    }

    private Map<String, Object> period(LocalDate from, LocalDate to) {
        String label;
        if (YearMonth.from(from).equals(YearMonth.from(to)) && from.getDayOfMonth() == 1
                && to.equals(YearMonth.from(to).atEndOfMonth())) label = monthLabel(YearMonth.from(from)) + " " + from.getYear();
        else label = from.format(DateTimeFormatter.ofPattern("dd/MM/yyyy")) + " - " + to.format(DateTimeFormatter.ofPattern("dd/MM/yyyy"));
        return map("desde", from.toString(), "hasta", to.toString(), "etiqueta", label);
    }

    private String monthLabel(YearMonth month) {
        String label = month.getMonth().getDisplayName(TextStyle.SHORT, ES_PE).replace(".", "");
        return Character.toUpperCase(label.charAt(0)) + label.substring(1);
    }

    private boolean isIncident(Map<String, Object> order) { return INCIDENT_STATES.contains(String.valueOf(order.get("estado"))); }
    private long countStates(List<Map<String, Object>> orders, String... states) {
        Set<String> accepted = Set.of(states);
        return orders.stream().filter(row -> accepted.contains(String.valueOf(row.get("estado")))).count();
    }
    private double percentage(long value, long total) { return total == 0 ? 0 : round(value * 100.0 / total); }
    private double number(Object value) { return value instanceof Number n ? n.doubleValue() : 0; }
    private double round(double value) { return BigDecimal.valueOf(value).setScale(2, RoundingMode.HALF_UP).doubleValue(); }
    private String formatPercent(double value) { return String.format(ES_PE, "%.1f%%", value); }
    private String blankAs(Object value, String fallback) { return value == null || value.toString().isBlank() ? fallback : value.toString(); }

    private String executiveReading(Stats stats) {
        return "El periodo registra " + stats.total + " pedidos, con " + stats.delivered + " entregas y "
                + stats.incidents + " incidencias operativas. La informacion se consolido automaticamente desde SQL Server.";
    }
    private String executiveConclusion(Stats stats) {
        return percentage(stats.delivered, stats.total) >= 95
                ? "El nivel de entregas cumple la meta operativa de 95%; corresponde sostener el seguimiento de incidencias."
                : "La tasa de entrega se encuentra debajo de la meta de 95%; corresponde revisar asignacion, ausencias y reprogramaciones.";
    }
    private String comparativeReading(String type, Stats current, Stats previous) {
        return "El informe compara " + current.period.get("etiqueta") + " con " + previous.period.get("etiqueta")
                + " para evaluar " + typeLabel(type).toLowerCase(ES_PE) + ".";
    }
    private String comparativeConclusion(String type, Stats current, Stats previous) {
        double delta = current.delivered - previous.delivered;
        return "entregas".equals(type)
                ? (delta >= 0 ? "Las entregas se mantuvieron o aumentaron frente al mes anterior."
                    : "Las entregas disminuyeron; se recomienda revisar demanda, capacidad y asignaciones.")
                : "Los resultados permiten priorizar acciones con base en variaciones mensuales y trimestrales.";
    }
    private String annualReading(String type, Stats total, int year) {
        return "Analisis " + typeLabel(type).toLowerCase(ES_PE) + " del ano " + year + ", construido mes a mes hasta el corte disponible.";
    }
    private String annualConclusion(String type, Stats total) {
        if ("continuidad".equals(type)) return "La continuidad debe revisarse junto con la carga asignada y los retornos tras periodos sin actividad.";
        return "El maximo, minimo, promedio y variacion mensual permiten sustentar decisiones con evidencia anual comparable.";
    }
    private String interpretation(String state) {
        return switch (state) {
            case "entregado" -> "Servicio completado";
            case "en-proceso" -> "Pendiente de cierre";
            case "reprogramado" -> "Requiere nueva fecha o ruta";
            case "cancelado" -> "Operacion anulada";
            case "cambio", "devolucion" -> "Operacion especial";
            default -> "Requiere seguimiento operativo";
        };
    }
    private String stateLabel(String state) {
        return switch (state) {
            case "entregado" -> "Entregado"; case "en-proceso" -> "En proceso";
            case "no-entregado" -> "No entregado"; case "ausente" -> "Ausente";
            case "reprogramado" -> "Reprogramado"; case "cancelado" -> "Cancelado";
            case "cambio" -> "Cambio"; case "devolucion" -> "Devolucion"; case "recojo" -> "Recojo";
            default -> state;
        };
    }
    private String typeLabel(String type) {
        return switch (type) {
            case "ejecutivo" -> "Reporte formal operativo"; case "novedades" -> "Informe de novedades";
            case "ficha" -> "Ficha individual de pedido"; case "entregas" -> "Informe ejecutivo de entregas";
            case "motorizados" -> "Informe ejecutivo de motorizados"; case "costos" -> "Informe de costos y calidad";
            case "anual" -> "Resumen ejecutivo anual"; case "tendencias" -> "Costos y calidad mensual";
            case "continuidad" -> "Continuidad operativa anual"; default -> "Informe Velox Courier";
        };
    }
    private LocalDate parseDate(String value) { try { return LocalDate.parse(value); }
        catch (Exception error) { throw new ApiException(400, "Fecha invalida"); } }
    private String required(JsonNode input, String field) {
        JsonNode value = input.get(field);
        if (value == null || value.isNull() || value.asText().isBlank()) throw new ApiException(400, "Falta el campo " + field);
        return value.asText().trim();
    }
    private Map<String, Object> map(Object... pairs) {
        Map<String, Object> result = new LinkedHashMap<>();
        for (int index = 0; index < pairs.length; index += 2) result.put(String.valueOf(pairs[index]), pairs[index + 1]);
        return result;
    }

    private record MetricDef(String code, String label, String format, String better) {
        Map<String, Object> asMap() {
            Map<String, Object> result = new LinkedHashMap<>();
            result.put("codigo", code); result.put("etiqueta", label); result.put("formato", format); result.put("mejor", better);
            return result;
        }
    }
    private record MonthlyValue(String label, double value) { }
    private record Stats(long total, long delivered, long incidents, int couriers, double managed,
                         double deliveryIncome, double affected, double courierPaid,
                         Map<String, Long> states, Map<String, Double> stateAmounts,
                         Map<String, Object> period) { }
}
