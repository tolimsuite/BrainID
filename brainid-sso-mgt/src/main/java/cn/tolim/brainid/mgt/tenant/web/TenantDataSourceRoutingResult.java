package cn.tolim.brainid.mgt.tenant.web;

public record TenantDataSourceRoutingResult(
        boolean enabled,
        String routedDatabase,
        String expectedDatabase,
        boolean matched) {
}