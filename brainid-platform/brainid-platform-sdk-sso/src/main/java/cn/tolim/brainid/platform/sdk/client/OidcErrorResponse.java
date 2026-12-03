package cn.tolim.brainid.platform.sdk.client;

import com.fasterxml.jackson.annotation.JsonAlias;
import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import com.fasterxml.jackson.annotation.JsonProperty;

@JsonIgnoreProperties(ignoreUnknown = true)
record OidcErrorResponse(
        String error,
        @JsonProperty("error_description")
        @JsonAlias("errorDescription")
        String errorDescription,
        String code,
        String detail,
        String title,
        String traceId) {

    String resolvedError(int statusCode) {
        if (error != null && !error.isBlank()) {
            return error;
        }
        if (code != null && !code.isBlank()) {
            return code;
        }
        return "HTTP_" + statusCode;
    }

    String resolvedDescription() {
        if (errorDescription != null && !errorDescription.isBlank()) {
            return errorDescription;
        }
        if (detail != null && !detail.isBlank()) {
            return detail;
        }
        return title;
    }
}
