package cn.tolim.brainid.communal.data.authz.decision;

import java.util.List;

public record DataObligation(
        String dataset,
        DataScope scope,
        RowFilterNode rowFilter,
        List<ColumnMask> columnMasks) {

    public DataObligation {
        if (dataset == null) {
            throw new IllegalArgumentException("dataset must not be null");
        }
        if (scope == null) {
            throw new IllegalArgumentException("scope must not be null");
        }
        if (columnMasks == null) {
            throw new IllegalArgumentException("columnMasks must not be null");
        }
        columnMasks = List.copyOf(columnMasks);
    }
}
