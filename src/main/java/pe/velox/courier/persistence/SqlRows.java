package pe.velox.courier.persistence;

import jakarta.persistence.Query;
import java.sql.Date;
import java.sql.Time;
import java.sql.Timestamp;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

public final class SqlRows {
    private SqlRows() { }

    public static List<Map<String, Object>> list(Query query, String... columns) {
        List<Map<String, Object>> rows = new ArrayList<>();
        for (Object result : query.getResultList()) rows.add(row(result, columns));
        return rows;
    }

    public static Map<String, Object> one(Query query, String... columns) {
        List<?> values = query.setMaxResults(1).getResultList();
        return values.isEmpty() ? null : row(values.get(0), columns);
    }

    public static Map<String, Object> row(Object result, String... columns) {
        Object[] values = result instanceof Object[] array ? array : new Object[] { result };
        if (values.length != columns.length) {
            throw new IllegalArgumentException("La cantidad de columnas no coincide con el resultado SQL");
        }
        Map<String, Object> row = new LinkedHashMap<>();
        for (int index = 0; index < columns.length; index++) {
            row.put(columns[index], normalize(values[index]));
        }
        return row;
    }

    public static Object normalize(Object value) {
        if (value instanceof Timestamp timestamp) {
            return timestamp.toLocalDateTime().format(DateTimeFormatter.ISO_LOCAL_DATE_TIME);
        }
        if (value instanceof Date date) return date.toLocalDate().toString();
        if (value instanceof Time time) return time.toLocalTime().toString();
        return value;
    }

    public static long number(Object value) {
        return value instanceof Number number ? number.longValue() : 0L;
    }
}
