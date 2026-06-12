package top.codeflux.resumeMate.persistence.mybatis;

@FunctionalInterface
public interface RowMapper<T> {
    T mapRow(Row row, int rowNum);
}
