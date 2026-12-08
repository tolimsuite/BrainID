package cn.tolim.brainid.application.repository;

import java.util.List;
import java.util.Objects;

public record NewClient(
        String clientId,
        String clientSecretHash,
        String name,
        List<String> redirectUris,
        List<String> grantTypes,
        List<String> scopes,
        List<String> accessPaths,
        List<String> ipWhitelist,
        int accessTokenTtlSeconds,
        Integer refreshTokenTtlSeconds) {

    public NewClient {
        Objects.requireNonNull(clientId, "clientId must not be null");
        Objects.requireNonNull(clientSecretHash, "clientSecretHash must not be null");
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

    // carries the secret hash; keep it out of the generated record toString
    @Override
    public String toString() {
        return "NewClient[clientId=" + clientId + ", name=" + name + "]";
    }
}