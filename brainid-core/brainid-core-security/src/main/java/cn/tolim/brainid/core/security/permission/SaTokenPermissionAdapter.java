package cn.tolim.brainid.core.security.permission;

import java.util.List;

import cn.dev33.satoken.stp.StpInterface;

public final class SaTokenPermissionAdapter implements StpInterface {

    private final RolePermissionSource source;

    public SaTokenPermissionAdapter(RolePermissionSource source) {
        this.source = source;
    }

    @Override
    public List<String> getPermissionList(Object loginId, String loginType) {
        return source.permissions(String.valueOf(loginId));
    }

    @Override
    public List<String> getRoleList(Object loginId, String loginType) {
        return source.roles(String.valueOf(loginId));
    }
}