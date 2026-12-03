package cn.tolim.brainid.platform.sdk.manifest.model;

import java.util.List;

public record ManifestDataPermission(
        String code,
        String name,
        String dataset,
        List<String> actions,
        List<String> fields) {

    public ManifestDataPermission {
        actions = actions == null ? List.of() : List.copyOf(actions);
        fields = fields == null ? List.of() : List.copyOf(fields);
    }
}
