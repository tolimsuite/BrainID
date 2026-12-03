package cn.tolim.brainid.platform.sdk.model;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;

import java.util.List;

@JsonIgnoreProperties(ignoreUnknown = true)
public record AuthorizationRowFilter(
        List<AuthorizationRowFilter> all,
        List<AuthorizationRowFilter> any,
        String field,
        FilterOperator op,
        List<String> values) {

    public AuthorizationRowFilter {
        if (all != null) {
            all = List.copyOf(all);
        }
        if (any != null) {
            any = List.copyOf(any);
        }
        if (values != null) {
            values = List.copyOf(values);
        }
    }
}
