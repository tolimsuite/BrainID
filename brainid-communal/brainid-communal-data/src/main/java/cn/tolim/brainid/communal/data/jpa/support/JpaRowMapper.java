package cn.tolim.brainid.communal.data.jpa.support;

import org.springframework.jdbc.core.RowMapper;
import org.springframework.jdbc.support.JdbcUtils;

import java.sql.ResultSet;
import java.sql.ResultSetMetaData;
import java.sql.SQLException;

public final class JpaRowMapper<T> implements RowMapper<T> {

    private final JpaEntityMetadata metadata;

    public JpaRowMapper(Class<T> entityClass) {
        this.metadata = JpaEntityMetadata.of(entityClass);
    }

    @Override
    public T mapRow(ResultSet resultSet, int rowNum) throws SQLException {
        T entity = newEntity();
        ResultSetMetaData resultSetMetaData = resultSet.getMetaData();
        for (int index = 1; index <= resultSetMetaData.getColumnCount(); index++) {
            String label = resultSetMetaData.getColumnLabel(index);
            JpaEntityMetadata.ColumnMapping mapping = metadata.columnForLabel(label);
            if (mapping == null) {
                continue;
            }
            Object value = JdbcUtils.getResultSetValue(resultSet, index, mapping.field().getType());
            if (value != null) {
                mapping.write(entity, value);
            }
        }
        return entity;
    }

    private T newEntity() {
        try {
            return (T) metadata.entityClass().getDeclaredConstructor().newInstance();
        } catch (ReflectiveOperationException exception) {
            throw new IllegalStateException(
                    "Entity " + metadata.entityClass().getName() + " needs an accessible no-arg constructor",
                    exception);
        }
    }
}
