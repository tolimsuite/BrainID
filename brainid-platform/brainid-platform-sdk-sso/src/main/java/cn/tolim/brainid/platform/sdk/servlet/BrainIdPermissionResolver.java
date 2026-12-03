package cn.tolim.brainid.platform.sdk.servlet;

import jakarta.servlet.http.HttpServletRequest;

@FunctionalInterface
public interface BrainIdPermissionResolver {

    String permissionCode(HttpServletRequest request);
}
