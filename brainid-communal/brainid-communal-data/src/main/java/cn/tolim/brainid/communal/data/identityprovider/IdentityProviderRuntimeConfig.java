package cn.tolim.brainid.communal.data.identityprovider;

public record IdentityProviderRuntimeConfig(
        String endpoint,
        String apiKey,
        int timeoutSeconds) {
}