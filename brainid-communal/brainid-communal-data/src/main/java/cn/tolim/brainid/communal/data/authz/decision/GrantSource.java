package cn.tolim.brainid.communal.data.authz.decision;

public record GrantSource(
        SourceType type,
        String id,
        String code,
        String name) {

    public GrantSource {
        if (type == null) {
            throw new IllegalArgumentException("type must not be null");
        }
        if (id == null) {
            throw new IllegalArgumentException("id must not be null");
        }
        if (code == null) {
            throw new IllegalArgumentException("code must not be null");
        }
    }
}
