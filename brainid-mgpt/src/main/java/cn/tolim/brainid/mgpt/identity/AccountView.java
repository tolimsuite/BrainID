package cn.tolim.brainid.mgpt.identity;

import cn.tolim.brainid.mgpt.organization.OrganizationCastView;

import java.util.Map;

public record AccountView(
        String id,
        String userId,
        String username,
        String displayName,
        String appId,
        String appName,
        String relatedUsername,
        String relatedPassword,
        String createType,
        String strategyId,
        String strategyName,
        Integer status,
        String instId,
        String instName,
        Map<String, OrganizationCastView> orgCast) {
}
