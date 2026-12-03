package cn.tolim.brainid.communal.data.authz.decision;

public record ColumnMask(
        String column,
        ColumnMaskStrategy strategy,
        Integer keepPrefix,
        Integer keepSuffix,
        String mask) {

    public ColumnMask {
        if (column == null) {
            throw new IllegalArgumentException("column must not be null");
        }
        if (strategy == null) {
            throw new IllegalArgumentException("strategy must not be null");
        }
    }
}
