package cn.tolim.brainid.platform.sdk.model;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;

@JsonIgnoreProperties(ignoreUnknown = true)
public record AuthorizationColumnMask(
        String column,
        ColumnMaskStrategy strategy,
        Integer keepPrefix,
        Integer keepSuffix,
        String mask) {

    public AuthorizationColumnMask {
        if (column == null || column.isBlank()) {
            throw new IllegalArgumentException("column is required");
        }
        if (strategy == null) {
            throw new IllegalArgumentException("strategy is required");
        }
    }
}
