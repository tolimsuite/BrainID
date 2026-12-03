package cn.tolim.brainid.platform.sdk.manifest.model;

import java.util.List;

public record BrainIdManifest(
        String appId,
        String appName,
        String version,
        List<ManifestApiPermission> apiPermissions,
        List<ManifestMenuPermission> menuPermissions,
        List<ManifestButtonPermission> buttonPermissions,
        List<ManifestDataPermission> dataPermissions) {

    public BrainIdManifest {
        if (appId == null || appId.isBlank()) {
            throw new IllegalArgumentException("appId is required");
        }
        if (appName == null || appName.isBlank()) {
            throw new IllegalArgumentException("appName is required");
        }
        apiPermissions = apiPermissions == null ? List.of() : List.copyOf(apiPermissions);
        menuPermissions = menuPermissions == null ? List.of() : List.copyOf(menuPermissions);
        buttonPermissions = buttonPermissions == null ? List.of() : List.copyOf(buttonPermissions);
        dataPermissions = dataPermissions == null ? List.of() : List.copyOf(dataPermissions);
        BrainIdManifestValidator.validate(
                appId,
                appName,
                apiPermissions,
                menuPermissions,
                buttonPermissions,
                dataPermissions);
    }
}
