package cn.tolim.brainid.communal.data.common.support;

import cn.tolim.brainid.communal.data.common.entity.DbTableColumn;
import cn.tolim.brainid.communal.data.common.entity.DbTableMetaData;

import java.sql.ResultSet;
import java.sql.ResultSetMetaData;
import java.sql.SQLException;
import java.util.Locale;

public final class JdbcMetadataReader {

    private JdbcMetadataReader() {
    }

    public static DbTableMetaData read(ResultSet resultSet) {
        try {
            ResultSetMetaData metadata = resultSet.getMetaData();
            DbTableMetaData table = new DbTableMetaData(metadata.getTableName(1));
            int columnCount = metadata.getColumnCount();
            for (int index = 1; index <= columnCount; index++) {
                DbTableColumn column = new DbTableColumn(
                        metadata.getColumnName(index).toLowerCase(Locale.ROOT),
                        metadata.getColumnTypeName(index),
                        metadata.getPrecision(index),
                        metadata.getScale(index));
                table.getColumns().add(column);
                table.getColumnsMap().put(column.getColumn(), column);
            }
            return table;
        } catch (SQLException e) {
            throw new IllegalStateException("Failed to read JDBC result set metadata", e);
        }
    }
}
