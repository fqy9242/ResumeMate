package top.codeflux.resumeMate.persistence.mybatis;

import java.lang.reflect.Method;
import java.time.LocalDateTime;
import java.time.ZoneId;
import java.util.Date;
import java.util.Locale;
import java.util.Map;

public class Row {

    private final Map<String, Object> values;

    public Row(Map<String, Object> values) {
        this.values = values == null ? Map.of() : values;
    }

    public String getString(String column) {
        Object value = value(column);
        return value == null ? null : value.toString();
    }

    public int getInt(String column) {
        Object value = value(column);
        if (value == null) {
            return 0;
        }
        return value instanceof Number number ? number.intValue() : Integer.parseInt(value.toString());
    }

    public boolean getBoolean(String column) {
        Object value = value(column);
        if (value == null) {
            return false;
        }
        if (value instanceof Boolean bool) {
            return bool;
        }
        if (value instanceof Number number) {
            return number.intValue() != 0;
        }
        String text = value.toString();
        return "1".equals(text) || Boolean.parseBoolean(text);
    }

    public LocalDateTime getDateTime(String column) {
        Object value = value(column);
        if (value == null) {
            return null;
        }
        if (value instanceof LocalDateTime dateTime) {
            return dateTime;
        }
        if (value instanceof Date date) {
            return LocalDateTime.ofInstant(date.toInstant(), ZoneId.systemDefault());
        }
        try {
            Method method = value.getClass().getMethod("toLocalDateTime");
            Object converted = method.invoke(value);
            if (converted instanceof LocalDateTime dateTime) {
                return dateTime;
            }
        } catch (ReflectiveOperationException ignored) {
            // Fall through to string parsing.
        }
        return LocalDateTime.parse(value.toString().replace(' ', 'T'));
    }

    public Object getObject(String column) {
        return value(column);
    }

    private Object value(String column) {
        if (values.containsKey(column)) {
            return values.get(column);
        }
        String normalizedColumn = normalize(column);
        for (Map.Entry<String, Object> entry : values.entrySet()) {
            if (normalize(entry.getKey()).equals(normalizedColumn)) {
                return entry.getValue();
            }
        }
        return null;
    }

    private String normalize(String value) {
        return value == null ? "" : value.replace("_", "").toLowerCase(Locale.ROOT);
    }
}
