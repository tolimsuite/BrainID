package cn.tolim.brainid.platform.sdk.model;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;

@JsonIgnoreProperties(ignoreUnknown = true)
public record AuthorizationDataset(String dataset, DataDefault defaultScope, int policyCount) {

    public AuthorizationDataset {
        if (dataset == null) {
            throw new IllegalArgumentException("dataset is required");
        }
        if (defaultScope == null) {
            throw new IllegalArgumentException("defaultScope is required");
        }
    }
}
