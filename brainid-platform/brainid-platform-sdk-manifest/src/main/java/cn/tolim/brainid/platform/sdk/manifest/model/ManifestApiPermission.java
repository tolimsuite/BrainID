package cn.tolim.brainid.platform.sdk.manifest.model;

public record ManifestApiPermission(
        String code,
        String name,
        String method,
        String path,
        String description) {
}
