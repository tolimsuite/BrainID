package cn.tolim.brainid.core.tenant.context;

import java.util.Optional;

import cn.tolim.brainid.core.tenant.domain.TenantCode;

public final class TenantHeaderResolver {

    public static final String HEADER_NAME = "X-Tenant-Id";

    public Optional<TenantCode> resolve(String headerValue) {
        if (headerValue == null || headerValue.isBlank()) {
            return Optional.empty();
        }
        return Optional.of(TenantCode.of(headerValue));
    }
}