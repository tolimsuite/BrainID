package cn.tolim.brainid.communal.protocol.oauth20.ciba;

import com.fasterxml.jackson.annotation.JsonProperty;

import java.util.List;
import java.util.Set;

public final class CibaViews {

    private CibaViews() {
    }

    public record Backchannel(
            String authReqId,
            int expiresIn,
            int interval,
            String bindingMessage) {
    }

    public record BackchannelResponse(
            @JsonProperty("auth_req_id") String authReqId,
            @JsonProperty("expires_in") int expiresIn,
            @JsonProperty("interval") int interval,
            @JsonProperty("binding_message") String bindingMessage) {
    }

    public record Approval(
            String authReqId,
            String clientId,
            List<String> scopes,
            String bindingMessage,
            String status) {
    }

    public record Decision(
            String authReqId,
            String status) {
    }

    public record Approved(
            String userId,
            Set<String> scopes) {
    }

    public record PendingPage(
            List<Approval> items,
            int page,
            int size,
            long total) {
    }
}