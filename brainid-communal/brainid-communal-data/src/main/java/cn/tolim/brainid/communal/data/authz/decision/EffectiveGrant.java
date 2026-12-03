package cn.tolim.brainid.communal.data.authz.decision;

public record EffectiveGrant(
        String code,
        String resourceName,
        String resourceType,
        GrantSource source) {

    public EffectiveGrant {
        if (code == null) {
            throw new IllegalArgumentException("code must not be null");
        }
        if (resourceName == null) {
            throw new IllegalArgumentException("resourceName must not be null");
        }
        if (resourceType == null) {
            throw new IllegalArgumentException("resourceType must not be null");
        }
        if (source == null) {
            throw new IllegalArgumentException("source must not be null");
        }
    }
}
