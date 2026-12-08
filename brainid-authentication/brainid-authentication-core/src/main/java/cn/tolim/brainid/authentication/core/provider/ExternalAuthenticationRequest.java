package cn.tolim.brainid.authentication.core.provider;

public record ExternalAuthenticationRequest(String code, String redirectUri) {

    public ExternalAuthenticationRequest {
        if (code == null || code.isBlank()) {
            throw new IllegalArgumentException("code must not be blank");
        }
        if (redirectUri == null || redirectUri.isBlank()) {
            throw new IllegalArgumentException("redirectUri must not be blank");
        }
    }
}