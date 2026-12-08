package cn.tolim.brainid.mgt.tenant.web;

import java.util.List;

public record TenantPageResponse(
        List<TenantSummary> items,
        int page,
        int size,
        long total) {
}