package cn.tolim.brainid.communal.data.jpa.support;

import java.util.ArrayList;
import java.util.List;
import java.util.StringJoiner;

public final class JpaMapperSqlProvider {

    public String insert(Object entity) {
        if (entity == null) {
            throw new IllegalArgumentException("entity must not be null");
        }
        JpaEntityMetadata metadata = JpaEntityMetadata.of(entity.getClass());
        metadata.assignGeneratedId(entity);
        List<JpaEntityMetadata.ColumnMapping> columns = new ArrayList<>();
        for (JpaEntityMetadata.ColumnMapping column : metadata.columns()) {
            if (column.read(entity) != null) {
                columns.add(column);
            }
        }
        if (columns.isEmpty()) {
            throw new IllegalStateException(
                    "No insertable columns for entity " + entity.getClass().getName());
        }
        StringJoiner columnNames = new StringJoiner(", ");
        StringJoiner values = new StringJoiner(", ");
        for (JpaEntityMetadata.ColumnMapping column : columns) {
            columnNames.add(column.column());
            values.add("#{" + column.field().getName() + "}");
        }
        return "insert into " + metadata.tableName()
                + " (" + columnNames + ") values (" + values + ")";
    }
}
