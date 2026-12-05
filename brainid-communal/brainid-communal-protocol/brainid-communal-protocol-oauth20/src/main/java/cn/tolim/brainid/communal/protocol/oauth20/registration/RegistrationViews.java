package cn.tolim.brainid.communal.protocol.oauth20.registration;

import com.fasterxml.jackson.annotation.JsonProperty;

import java.util.List;

public final class RegistrationViews {

    private RegistrationViews() {
    }

    public record Request(
            @JsonProperty("redirect_uris") List<String> redirectUris,
            @JsonProperty("grant_types") List<String> grantTypes,
            @JsonProperty("response_types") List<String> responseTypes,
            @JsonProperty("client_name") String clientName,
            @JsonProperty("scope") String scope,
            @JsonProperty("token_endpoint_auth_method") String tokenEndpointAuthMethod) {
    }

    public record Response(
            @JsonProperty("client_id") String clientId,
            @JsonProperty("client_secret") String clientSecret,
            @JsonProperty("client_id_issued_at") long clientIdIssuedAt,
            @JsonProperty("client_secret_expires_at") long clientSecretExpiresAt,
            @JsonProperty("token_endpoint_auth_method") String tokenEndpointAuthMethod,
            @JsonProperty("grant_types") List<String> grantTypes,
            @JsonProperty("response_types") List<String> responseTypes,
            @JsonProperty("redirect_uris") List<String> redirectUris,
            @JsonProperty("client_name") String clientName,
            @JsonProperty("scope") String scope) {
    }

    public record Registration(
            Response response,
            String location) {
    }
}