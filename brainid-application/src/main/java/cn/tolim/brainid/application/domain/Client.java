package cn.tolim.brainid.application.domain;

import java.time.Instant;
import java.util.List;
import java.util.Objects;

public record Client(
        long id,
        String clientId,
        String clientSecretHash,
        String name,
        List<String> redirectUris,
        List<String> grantTypes,
        List<String> scopes,
        List<String> accessPaths,
        List<String> ipWhitelist,
        int accessTokenTtlSeconds,
        Integer refreshTokenTtlSeconds,
        ClientStatus status,
        Instant createdAt,
        Instant updatedAt,
        int version) {

    public Client {
        Objects.requireNonNull(clientId, "clientId must not be null");
        Objects.requireNonNull(clientSecretHash, "clientSecretHash must not be null");
        Objects.requireNonNull(name, "name must not be null");
        Objects.requireNonNull(redirectUris, "redirectUris must not be null");
        Objects.requireNonNull(grantTypes, "grantTypes must not be null");
        Objects.requireNonNull(scopes, "scopes must not be null");
        Objects.requireNonNull(accessPaths, "accessPaths must not be null");
        Objects.requireNonNull(ipWhitelist, "ipWhitelist must not be null");
        Objects.requireNonNull(status, "status must not be null");
        Objects.requireNonNull(createdAt, "createdAt must not be null");
        Objects.requireNonNull(updatedAt, "updatedAt must not be null");
        redirectUris = List.copyOf(redirectUris);
        grantTypes = List.copyOf(grantTypes);
        scopes = List.copyOf(scopes);
        accessPaths = List.copyOf(accessPaths);
        ipWhitelist = List.copyOf(ipWhitelist);
    }

    // the generated record toString would print the stored secret hash into logs
    @Override
    public String toString() {
        return "Client[id=" + id
                + ", clientId=" + clientId
                + ", name=" + name
                + ", redirectUris=" + redirectUris
                + ", grantTypes=" + grantTypes
                + ", scopes=" + scopes
                + ", accessPaths=" + accessPaths
                + ", ipWhitelist=" + ipWhitelist
                + ", accessTokenTtlSeconds=" + accessTokenTtlSeconds
                + ", refreshTokenTtlSeconds=" + refreshTokenTtlSeconds
                + ", status=" + status
                + ", createdAt=" + createdAt
                + ", updatedAt=" + updatedAt
                + ", version=" + version + "]";
    }
}