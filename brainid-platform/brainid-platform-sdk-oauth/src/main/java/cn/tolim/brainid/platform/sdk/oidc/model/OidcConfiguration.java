package cn.tolim.brainid.platform.sdk.oidc.model;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import com.fasterxml.jackson.annotation.JsonProperty;

import java.net.URI;
import java.util.Set;

@JsonIgnoreProperties(ignoreUnknown = true)
public record OidcConfiguration(
        URI issuer,
        @JsonProperty("authorization_endpoint") URI authorizationEndpoint,
        @JsonProperty("token_endpoint") URI tokenEndpoint,
        @JsonProperty("userinfo_endpoint") URI userinfoEndpoint,
        @JsonProperty("jwks_uri") URI jwksUri,
        @JsonProperty("end_session_endpoint") URI endSessionEndpoint,
        @JsonProperty("revocation_endpoint") URI revocationEndpoint,
        @JsonProperty("scopes_supported") Set<String> scopesSupported,
        @JsonProperty("grant_types_supported") Set<String> grantTypesSupported,
        @JsonProperty("response_types_supported") Set<String> responseTypesSupported,
        @JsonProperty("token_endpoint_auth_methods_supported")
        Set<String> tokenEndpointAuthMethodsSupported,
        @JsonProperty("id_token_signing_alg_values_supported")
        Set<String> idTokenSigningAlgValuesSupported,
        @JsonProperty("code_challenge_methods_supported")
        Set<String> codeChallengeMethodsSupported) {

    public OidcConfiguration {
        issuer = requireEndpoint(issuer, "issuer");
        authorizationEndpoint = requireEndpoint(
                authorizationEndpoint, "authorization_endpoint");
        tokenEndpoint = requireEndpoint(tokenEndpoint, "token_endpoint");
        jwksUri = requireEndpoint(jwksUri, "jwks_uri");
        if (userinfoEndpoint != null) {
            userinfoEndpoint = requireEndpoint(userinfoEndpoint, "userinfo_endpoint");
        }
        if (endSessionEndpoint != null) {
            endSessionEndpoint = requireEndpoint(
                    endSessionEndpoint, "end_session_endpoint");
        }
        if (revocationEndpoint != null) {
            revocationEndpoint = requireEndpoint(
                    revocationEndpoint, "revocation_endpoint");
        }
        scopesSupported = copy(scopesSupported);
        grantTypesSupported = copy(grantTypesSupported);
        responseTypesSupported = copy(responseTypesSupported);
        tokenEndpointAuthMethodsSupported = copy(tokenEndpointAuthMethodsSupported);
        idTokenSigningAlgValuesSupported = copy(idTokenSigningAlgValuesSupported);
        codeChallengeMethodsSupported = copy(codeChallengeMethodsSupported);
    }

    private static URI requireEndpoint(URI value, String name) {
        if (value == null || !value.isAbsolute()) {
            throw new IllegalArgumentException(name + " must be an absolute URI");
        }
        String scheme = value.getScheme();
        if (scheme == null || value.getHost() == null
                || (!scheme.equalsIgnoreCase("http") && !scheme.equalsIgnoreCase("https"))) {
            throw new IllegalArgumentException(name + " must use http or https");
        }
        if (value.getUserInfo() != null) {
            throw new IllegalArgumentException(name + " must not contain user info");
        }
        if (value.getRawFragment() != null) {
            throw new IllegalArgumentException(name + " must not contain a fragment");
        }
        return value;
    }

    private static Set<String> copy(Set<String> value) {
        return value == null ? Set.of() : Set.copyOf(value);
    }
}
