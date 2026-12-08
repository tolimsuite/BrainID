package cn.tolim.brainid.authentication.web.tenant;

import java.util.Map;

public record TenantDirectoryResponse(
        String code,
        String name,
        Map<String, Object> branding) {
}