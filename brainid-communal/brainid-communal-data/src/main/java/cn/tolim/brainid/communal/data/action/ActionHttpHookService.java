package cn.tolim.brainid.communal.data.action;

import cn.tolim.brainid.communal.core.error.ValidationException;
import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;

import java.io.IOException;
import java.time.Clock;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

@Service
public class ActionHttpHookService {

    static final String TIMESTAMP_HEADER = "X-BrainID-Timestamp";

    private static final String FAILURE_CODE = "ACTION_HOOK_FAILED";

    private static final TypeReference<Map<String, Object>> RESPONSE_TYPE =
            new TypeReference<>() {
            };

    private final ObjectMapper mapper = new ObjectMapper();

    private final ActionService actionService;

    private final ActionHttpTransport transport;

    private final Clock clock;

    private final boolean enabled;

    private final boolean allowPrivate;

    public ActionHttpHookService(ActionService actionService, ActionHttpTransport transport,
                                 Clock clock,
                                 @Value("${brainid.action.http.enabled:true}") boolean enabled,
                                 @Value("${brainid.action.allow-private:false}")
                                 boolean allowPrivate) {
        this.actionService = actionService;
        this.transport = transport;
        this.clock = clock;
        this.enabled = enabled;
        this.allowPrivate = allowPrivate;
    }

    public Map<String, Object> preTokenClaims(String instId, String appId,
                                              ActionHttpPayload payload) {
        if (!enabled) {
            return Map.of();
        }
        List<ActionDefinition> actions = actionService.preTokenActions(instId).stream()
                .filter(action -> action.appliesTo(appId))
                .sorted(Comparator.comparingInt(ActionDefinition::sortIndex))
                .toList();
        Map<String, Object> merged = new LinkedHashMap<>();
        for (ActionDefinition action : actions) {
            Map<String, Object> response = invoke(action, payload);
            for (Map.Entry<String, Object> claim : response.entrySet()) {
                String name = claim.getKey();
                if (claim.getValue() == null || ActionService.isReservedClaim(name)
                        || payload.claims().containsKey(name) || merged.containsKey(name)) {
                    continue;
                }
                merged.put(name, claim.getValue());
            }
        }
        return merged;
    }

    private Map<String, Object> invoke(ActionDefinition action, ActionHttpPayload payload) {
        String secret = action.secret();
        if (secret == null || secret.isBlank()) {
            throw hookFailed(action, "no signing secret is configured");
        }
        ActionUrlGuard.requireAllowed(action.endpoint(), allowPrivate);
        long timestampSeconds = clock.instant().getEpochSecond();
        Map<String, String> headers = new LinkedHashMap<>();
        headers.put("Content-Type", "application/json");
        headers.put("X-BrainID-Action", action.name());
        headers.put(TIMESTAMP_HEADER, Long.toString(timestampSeconds));
        headers.put("X-BrainID-Signature", payload.signature(secret, timestampSeconds));
        ActionHttpResult result;
        try {
            result = transport.post(action.endpoint(), headers, payload.body());
        } catch (InterruptedException exception) {
            Thread.currentThread().interrupt();
            throw hookFailed(action, "the request was interrupted", exception);
        } catch (IOException exception) {
            throw hookFailed(action, "the request failed", exception);
        }
        if (result.status() < 200 || result.status() > 299) {
            throw hookFailed(action, "the endpoint responded with status " + result.status());
        }
        return responseClaims(action, result.body());
    }

    private Map<String, Object> responseClaims(ActionDefinition action, String body) {
        try {
            Map<String, Object> claims = mapper.readValue(body, RESPONSE_TYPE);
            if (claims == null) {
                throw hookFailed(action, "the response body is empty");
            }
            return claims;
        } catch (JsonProcessingException exception) {
            throw hookFailed(action, "the response body is not a JSON object", exception);
        }
    }

    private static ValidationException hookFailed(ActionDefinition action, String reason) {
        return new ValidationException(FAILURE_CODE,
                "HTTP action hook failed: " + action.name() + "; " + reason);
    }

    private static ValidationException hookFailed(ActionDefinition action, String reason,
                                                  Exception cause) {
        return new ValidationException(FAILURE_CODE,
                "HTTP action hook failed: " + action.name() + "; " + reason, cause);
    }
}