package cn.tolim.brainid.platform.sdk.model;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;

@JsonIgnoreProperties(ignoreUnknown = true)
public record PdpProblem(
        String type,
        String title,
        Integer status,
        String detail,
        String code,
        String traceId) {
}
