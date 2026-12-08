package cn.tolim.brainid.mgt.tenant.web;

import java.util.Map;

public record TenantProfileUpdateRequest(
        Map<String, Object> branding,
        Map<String, Object> settings,
        Map<String, Object> quota) {
}