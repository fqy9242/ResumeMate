package top.codeflux.resumeMate.persistence.mybatis;

import org.springframework.stereotype.Component;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;

@Component
public class MybatisPlusTemplate {

    private final RawSqlMapper mapper;

    public MybatisPlusTemplate(RawSqlMapper mapper) {
        this.mapper = mapper;
    }

    public <T> List<T> query(String sql, RowMapper<T> rowMapper, Object... args) {
        List<Map<String, Object>> rows = mapper.selectList(convertPlaceholders(sql), normalizeArgs(args));
        ArrayList<T> mapped = new ArrayList<>(rows.size());
        for (int index = 0; index < rows.size(); index++) {
            mapped.add(mapRow(rows.get(index), rowMapper, index));
        }
        return mapped;
    }

    public <T> T queryForObject(String sql, Class<T> requiredType, Object... args) {
        Object value = mapper.selectObject(convertPlaceholders(sql), normalizeArgs(args));
        return value == null ? null : convertValue(value, requiredType);
    }

    public <T> T queryForObject(String sql, RowMapper<T> rowMapper, Object... args) {
        List<T> rows = query(sql, rowMapper, args);
        return rows.isEmpty() ? null : rows.get(0);
    }

    public int update(String sql, Object... args) {
        return mapper.update(convertPlaceholders(sql), normalizeArgs(args));
    }

    public void execute(String sql) {
        mapper.update(sql, new Object[0]);
    }

    private <T> T mapRow(Map<String, Object> row, RowMapper<T> rowMapper, int rowNum) {
        return rowMapper.mapRow(new Row(row), rowNum);
    }

    private String convertPlaceholders(String sql) {
        StringBuilder builder = new StringBuilder(sql.length());
        int index = 0;
        for (int i = 0; i < sql.length(); i++) {
            char current = sql.charAt(i);
            if (current == '?') {
                builder.append("#{params[").append(index++).append("]}");
            } else {
                builder.append(current);
            }
        }
        return builder.toString();
    }

    private Object[] normalizeArgs(Object[] args) {
        Object[] normalized = new Object[args == null ? 0 : args.length];
        for (int i = 0; i < normalized.length; i++) {
            Object arg = args[i];
            normalized[i] = arg instanceof Boolean value ? (value ? 1 : 0) : arg;
        }
        return normalized;
    }

    private <T> T convertValue(Object value, Class<T> requiredType) {
        if (value == null) {
            return null;
        }
        if (requiredType.isInstance(value)) {
            return requiredType.cast(value);
        }
        if (requiredType == Integer.class) {
            return requiredType.cast(value instanceof Number number ? number.intValue() : Integer.parseInt(value.toString()));
        }
        if (requiredType == Long.class) {
            return requiredType.cast(value instanceof Number number ? number.longValue() : Long.parseLong(value.toString()));
        }
        if (requiredType == String.class) {
            return requiredType.cast(value.toString());
        }
        throw new IllegalArgumentException("Unsupported queryForObject type: " + requiredType.getName());
    }
}
