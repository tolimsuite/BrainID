package cn.tolim.brainid.core.security.permission;

import java.util.List;

public interface RolePermissionSource {

    List<String> permissions(String loginId);

    List<String> roles(String loginId);
}