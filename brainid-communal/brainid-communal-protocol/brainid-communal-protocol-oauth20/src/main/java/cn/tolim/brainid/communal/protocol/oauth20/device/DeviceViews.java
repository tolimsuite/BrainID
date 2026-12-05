package cn.tolim.brainid.communal.protocol.oauth20.device;

import com.fasterxml.jackson.annotation.JsonProperty;

import java.util.List;
import java.util.Set;

public final class DeviceViews {

    private DeviceViews() {
    }

    public record Authorization(
            String deviceCode,
            String userCode,
            int expiresIn,
            int interval) {
    }

    public record AuthorizationResponse(
            @JsonProperty("device_code") String deviceCode,
            @JsonProperty("user_code") String userCode,
            @JsonProperty("verification_uri") String verificationUri,
            @JsonProperty("verification_uri_complete") String verificationUriComplete,
            @JsonProperty("expires_in") int expiresIn,
            @JsonProperty("interval") int interval) {
    }

    public record Approval(
            String clientId,
            List<String> scopes,
            String status) {
    }

    public record Decision(
            String clientId,
            List<String> scopes,
            String status) {
    }

    public record Approved(
            String userId,
            Set<String> scopes) {
    }
}