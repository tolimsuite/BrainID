package cn.tolim.brainid.platform.sdk.spring;

import cn.tolim.brainid.platform.sdk.manifest.BrainIdManifestServlet;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.boot.context.properties.bind.DefaultValue;

import java.util.List;

@ConfigurationProperties(prefix = "brainid.platform")
public record BrainIdPlatformProperties(
        @DefaultValue("true") boolean enabled,
        String discoveryUri,
        String clientId,
        String clientSecret,
        String redirectUri,
        String postLogoutRedirectUri,
        String pdpBaseUrl,
        @DefaultValue("classpath:brainid-manifest.yaml") String manifestLocation,
        @DefaultValue(BrainIdManifestServlet.MANIFEST_PATH) String manifestPath,
        @DefaultValue List<String> excludedPaths,
        @DefaultValue({"openid", "profile", "email"}) List<String> scopes,
        @DefaultValue List<PermissionRule> permissionRules,
        @DefaultValue("true") boolean denyUnmappedPermissions) {

    public BrainIdPlatformProperties {
        excludedPaths = excludedPaths == null ? List.of() : List.copyOf(excludedPaths);
        scopes = scopes == null || scopes.isEmpty()
                ? List.of("openid", "profile", "email")
                : List.copyOf(scopes);
        permissionRules = permissionRules == null
                ? List.of()
                : List.copyOf(permissionRules);
        if (manifestLocation == null) {
            manifestLocation = "classpath:brainid-manifest.yaml";
        }
        if (manifestPath == null || manifestPath.isBlank()) {
            manifestPath = BrainIdManifestServlet.MANIFEST_PATH;
        }
    }

    public record PermissionRule(String method, String path, String permission) {
    }
}
