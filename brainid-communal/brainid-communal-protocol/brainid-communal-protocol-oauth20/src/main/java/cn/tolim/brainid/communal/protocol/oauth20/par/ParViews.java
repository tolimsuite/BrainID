package cn.tolim.brainid.communal.protocol.oauth20.par;

import com.fasterxml.jackson.annotation.JsonProperty;

public final class ParViews {

    private ParViews() {
    }

    public record Pushed(
            @JsonProperty("request_uri") String requestUri,
            @JsonProperty("expires_in") int expiresIn) {
    }
}