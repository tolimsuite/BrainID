package cn.tolim.brainid.communal.data.governance;

public record RoleGrantSource(GrantSourceType type, String id, String name) {

    public enum GrantSourceType {
        GROUP,
        ROLE
    }
}