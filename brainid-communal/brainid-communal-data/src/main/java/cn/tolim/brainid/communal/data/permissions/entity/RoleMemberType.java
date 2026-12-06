package cn.tolim.brainid.communal.data.permissions.entity;

public final class RoleMemberType {

    public static final String USER = "USER";

    public static final String USER_DYNAMIC = "USER-DYNAMIC";

    public static final String GROUP = "GROUP";

    public static final String GROUP_DYNAMIC = "GROUP-DYNAMIC";

    private RoleMemberType() {
    }

    public static boolean isUser(String type) {
        return USER.equalsIgnoreCase(type) || USER_DYNAMIC.equalsIgnoreCase(type);
    }

    public static boolean isGroup(String type) {
        return GROUP.equalsIgnoreCase(type) || GROUP_DYNAMIC.equalsIgnoreCase(type);
    }
}