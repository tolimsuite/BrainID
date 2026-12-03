package cn.tolim.brainid.mgpt.application.manifest;

public record ApplicationManifestSyncResult(
        String appId,
        String manifestVersion,
        String manifestUrl,
        int apiPermissions,
        int menuPermissions,
        int buttonPermissions,
        int dataPermissions) {
}
