package cn.tolim.brainid.platform.sdk.model;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;

import java.util.List;

@JsonIgnoreProperties(ignoreUnknown = true)
public record AuthorizationDataObligation(
        String dataset,
        DataScope scope,
        AuthorizationRowFilter rowFilter,
        List<AuthorizationColumnMask> columnMasks) {

    public AuthorizationDataObligation {
        if (dataset == null) {
            throw new IllegalArgumentException("dataset is required");
        }
        if (scope == null) {
            throw new IllegalArgumentException("scope is required");
        }
        if (columnMasks == null) {
            throw new IllegalArgumentException("columnMasks are required");
        }
        columnMasks = List.copyOf(columnMasks);
    }
}
