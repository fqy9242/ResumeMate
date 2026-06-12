package top.codeflux.resumeMate.persistence.mybatis;

import java.util.Map;

public class RawSqlProvider {

    public String sql(Map<String, Object> parameters) {
        return (String) parameters.get("sql");
    }
}
