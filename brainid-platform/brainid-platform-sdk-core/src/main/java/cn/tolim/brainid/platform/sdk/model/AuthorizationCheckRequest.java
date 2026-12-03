package cn.tolim.brainid.platform.sdk.model;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;

import java.util.HashSet;
import java.util.List;
import java.util.Set;

@JsonIgnoreProperties(ignoreUnknown = true)
public record AuthorizationCheckRequest(
        DecisionMode mode,
        boolean includeProvenance,
        List<AuthorizationItem> requests) {

    private static final int MAX_REQUESTS = 50;

    public AuthorizationCheckRequest {
        if (mode == null) {
            throw new IllegalArgumentException("mode is required");
        }
        if (requests == null || requests.isEmpty()) {
            throw new IllegalArgumentException("requests must contain between 1 and 50 items");
        }
        requests = List.copyOf(requests);
        if (requests.size() > MAX_REQUESTS) {
            throw new IllegalArgumentException("requests must contain between 1 and 50 items");
        }
        Set<String> codes = new HashSet<>();
        for (AuthorizationItem request : requests) {
            if (request == null) {
                throw new IllegalArgumentException("requests must not contain null");
            }
            if (!codes.add(request.code())) {
                throw new IllegalArgumentException("duplicate request code: " + request.code());
            }
        }
    }

    public static AuthorizationCheckRequest all(List<AuthorizationItem> requests) {
        return new AuthorizationCheckRequest(DecisionMode.ALL, false, requests);
    }

    public static AuthorizationCheckRequest any(List<AuthorizationItem> requests) {
        return new AuthorizationCheckRequest(DecisionMode.ANY, false, requests);
    }
}
