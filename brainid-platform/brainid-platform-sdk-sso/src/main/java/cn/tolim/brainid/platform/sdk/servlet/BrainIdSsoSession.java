package cn.tolim.brainid.platform.sdk.servlet;

import cn.tolim.brainid.platform.sdk.oidc.model.OidcTokenSet;

import java.io.Serializable;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.util.List;

public record BrainIdSsoSession(
        String userId,
        String username,
        String displayName,
        String email,
        String institution,
        String departmentId,
        String onlineTicket,
        String accessToken,
        String tokenType,
        String refreshToken,
        String idToken,
        String scope,
        Instant accessTokenExpiresAt,
        List<String> permissions,
        long tenantVersion,
        long appVersion) implements Serializable {

    private static final long serialVersionUID = 1L;

    public BrainIdSsoSession {
        if (userId == null || userId.isBlank()) {
            throw new IllegalArgumentException("userId is required");
        }
        if (username == null || username.isBlank()) {
            throw new IllegalArgumentException("username is required");
        }
        if (accessToken == null || accessToken.isBlank()) {
            throw new IllegalArgumentException("accessToken is required");
        }
        if (tokenType == null || tokenType.isBlank()) {
            tokenType = "Bearer";
        }
        permissions = permissions == null ? List.of() : List.copyOf(permissions);
    }

    public boolean isAccessTokenExpired(Clock clock, Duration skew) {
        return accessTokenExpiresAt != null
                && !clock.instant().plus(skew).isBefore(accessTokenExpiresAt);
    }

    public boolean hasPermission(String permissionCode) {
        return permissions.contains(permissionCode);
    }

    public String authorizationHeader() {
        return tokenType + " " + accessToken;
    }

    public BrainIdSsoSession withTokens(OidcTokenSet tokens) {
        return new BrainIdSsoSession(
                userId,
                username,
                displayName,
                email,
                institution,
                departmentId,
                onlineTicket,
                tokens.accessToken(),
                tokens.tokenType(),
                tokens.refreshToken() != null ? tokens.refreshToken() : refreshToken,
                tokens.idToken() != null ? tokens.idToken() : idToken,
                tokens.scope() != null ? tokens.scope() : scope,
                tokens.expiresAt(),
                permissions,
                tenantVersion,
                appVersion);
    }

    @Override
    public String toString() {
        return "BrainIdSsoSession[userId=" + userId
                + ", username=" + username
                + ", displayName=" + displayName
                + ", email=" + email
                + ", institution=" + institution
                + ", departmentId=" + departmentId
                + ", onlineTicket=" + onlineTicket
                + ", accessToken=***"
                + ", tokenType=" + tokenType
                + ", refreshToken=***"
                + ", idToken=***"
                + ", scope=" + scope
                + ", accessTokenExpiresAt=" + accessTokenExpiresAt
                + ", permissions=" + permissions
                + ", tenantVersion=" + tenantVersion
                + ", appVersion=" + appVersion
                + "]";
    }
}
