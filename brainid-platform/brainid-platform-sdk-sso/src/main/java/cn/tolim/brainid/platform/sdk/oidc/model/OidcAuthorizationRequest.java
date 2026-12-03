package cn.tolim.brainid.platform.sdk.oidc.model;

import java.net.URI;
import java.util.List;

public record OidcAuthorizationRequest(
        URI redirectUri,
        String state,
        String nonce,
        String codeVerifier,
        List<String> scopes,
        String prompt,
        String loginHint,
        Long maxAge) {

    public OidcAuthorizationRequest {
        if (redirectUri == null || !redirectUri.isAbsolute()) {
            throw new IllegalArgumentException("redirectUri must be an absolute URI");
        }
        if (state == null || state.isBlank()) {
            throw new IllegalArgumentException("state is required");
        }
        if (scopes == null || scopes.isEmpty()) {
            throw new IllegalArgumentException("scopes must not be empty");
        }
        scopes = List.copyOf(scopes);
        for (String scope : scopes) {
            if (scope == null || scope.isBlank()) {
                throw new IllegalArgumentException("scopes must not contain blank values");
            }
        }
        if (maxAge != null && maxAge < 0) {
            throw new IllegalArgumentException("maxAge must not be negative");
        }
    }

    public static Builder builder(URI redirectUri) {
        return new Builder(redirectUri);
    }

    @Override
    public String toString() {
        return "OidcAuthorizationRequest[redirectUri=" + redirectUri
                + ", state=" + state
                + ", nonce=" + nonce
                + ", codeVerifier=***"
                + ", scopes=" + scopes
                + ", prompt=" + prompt
                + ", loginHint=" + loginHint
                + ", maxAge=" + maxAge
                + "]";
    }

    public static final class Builder {

        private final URI redirectUri;
        private String state;
        private String nonce;
        private String codeVerifier;
        private List<String> scopes = List.of("openid", "profile", "email");
        private String prompt;
        private String loginHint;
        private Long maxAge;

        private Builder(URI redirectUri) {
            this.redirectUri = redirectUri;
        }

        public Builder state(String state) {
            this.state = state;
            return this;
        }

        public Builder nonce(String nonce) {
            this.nonce = nonce;
            return this;
        }

        public Builder codeVerifier(String codeVerifier) {
            this.codeVerifier = codeVerifier;
            return this;
        }

        public Builder scopes(String... scopes) {
            this.scopes = List.of(scopes);
            return this;
        }

        public Builder scopes(List<String> scopes) {
            this.scopes = scopes;
            return this;
        }

        public Builder prompt(String prompt) {
            this.prompt = prompt;
            return this;
        }

        public Builder loginHint(String loginHint) {
            this.loginHint = loginHint;
            return this;
        }

        public Builder maxAge(long maxAge) {
            this.maxAge = maxAge;
            return this;
        }

        public OidcAuthorizationRequest build() {
            return new OidcAuthorizationRequest(
                    redirectUri,
                    state,
                    nonce,
                    codeVerifier,
                    scopes,
                    prompt,
                    loginHint,
                    maxAge);
        }
    }
}
