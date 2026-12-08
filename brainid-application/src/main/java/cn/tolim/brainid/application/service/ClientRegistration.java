package cn.tolim.brainid.application.service;

import java.util.List;
import java.util.Objects;

public record ClientRegistration(
        String clientId,
        String name,
        List<String> redirectUris,
        List<String> grantTypes,
        List<String> scopes,
        List<String> accessPaths,
        List<String> ipWhitelist,
        int accessTokenTtlSeconds,
        Integer refreshTokenTtlSeconds) {

    public ClientRegistration {
        Objects.requireNonNull(clientId, "clientId must not be null");
        Objects.requireNonNull(name, "name must not be null");
        Objects.requireNonNull(redirectUris, "redirectUris must not be null");
        Objects.requireNonNull(grantTypes, "grantTypes must not be null");
        Objects.requireNonNull(scopes, "scopes must not be null");
        redirectUris = List.copyOf(redirectUris);
        grantTypes = List.copyOf(grantTypes);
        scopes = List.copyOf(scopes);
        accessPaths = accessPaths == null ? List.of() : List.copyOf(accessPaths);
        ipWhitelist = ipWhitelist == null ? List.of() : List.copyOf(ipWhitelist);
    }
}