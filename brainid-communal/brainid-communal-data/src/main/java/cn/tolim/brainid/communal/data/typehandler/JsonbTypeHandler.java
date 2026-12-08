package cn.tolim.brainid.communal.data.typehandler;

import java.sql.CallableStatement;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;

import org.apache.ibatis.type.BaseTypeHandler;
import org.apache.ibatis.type.JdbcType;
import org.postgresql.util.PGobject;
import tools.jackson.core.JacksonException;
import tools.jackson.databind.json.JsonMapper;

// entities using this handler must declare @TableName(autoResultMap = true) for reads to apply it
public class JsonbTypeHandler<T> extends BaseTypeHandler<T> {

    private static final String JSONB_TYPE = "jsonb";
    private static final JsonMapper JSON_MAPPER = JsonMapper.builder().build();

    private final Class<T> type;

    public JsonbTypeHandler(Class<T> type) {
        this.type = type;
    }

    @Override
    public void setNonNullParameter(PreparedStatement ps, int i, T parameter, JdbcType jdbcType) throws SQLException {
        PGobject value = new PGobject();
        value.setType(JSONB_TYPE);
        value.setValue(encode(parameter));
        ps.setObject(i, value);
    }

    @Override
    public T getNullableResult(ResultSet rs, String columnName) throws SQLException {
        return decode(rs.getString(columnName), "column " + columnName);
    }

    @Override
    public T getNullableResult(ResultSet rs, int columnIndex) throws SQLException {
        return decode(rs.getString(columnIndex), "column index " + columnIndex);
    }

    @Override
    public T getNullableResult(CallableStatement cs, int columnIndex) throws SQLException {
        return decode(cs.getString(columnIndex), "column index " + columnIndex);
    }

    private String encode(T parameter) {
        try {
            return JSON_MAPPER.writeValueAsString(parameter);
        } catch (JacksonException e) {
            throw new IllegalStateException("failed to encode jsonb value of type " + type.getName(), e);
        }
    }

    private T decode(String json, String location) {
        if (json == null) {
            return null;
        }
        try {
            return JSON_MAPPER.readValue(json, type);
        } catch (JacksonException e) {
            throw new IllegalStateException("failed to decode jsonb " + location + " as " + type.getName(), e);
        }
    }
}