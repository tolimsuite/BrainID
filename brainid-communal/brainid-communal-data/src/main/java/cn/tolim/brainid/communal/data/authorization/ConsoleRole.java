package cn.tolim.brainid.communal.data.authorization;

import cn.tolim.brainid.communal.core.error.ValidationException;

public enum ConsoleRole {

    INSTANCE_ADMIN(PolicyEngine.INSTANCE_ADMIN_ROLE),
    ORG_ADMIN(PolicyEngine.ORG_ADMIN_ROLE),
    PROJECT_ADMIN(PolicyEngine.PROJECT_ADMIN_ROLE);

    private final String roleName;

    ConsoleRole(String roleName) {
        this.roleName = roleName;
    }

    public String roleName() {
        return roleName;
    }

    public static boolean isConsoleRole(String roleName) {
        for (ConsoleRole role : values()) {
            if (role.roleName.equalsIgnoreCase(roleName)) {
                return true;
            }
        }
        return false;
    }

    public static ConsoleRole fromRoleName(String roleName) {
        for (ConsoleRole role : values()) {
            if (role.roleName.equalsIgnoreCase(roleName)) {
                return role;
            }
        }
        throw new ValidationException("CONSOLE_ROLE_INVALID",
                "Console role is not supported: " + roleName);
    }
}