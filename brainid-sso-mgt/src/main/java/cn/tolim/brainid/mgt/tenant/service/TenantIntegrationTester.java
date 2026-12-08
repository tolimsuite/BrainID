package cn.tolim.brainid.mgt.tenant.service;

public interface TenantIntegrationTester {

    Outcome test(String provider, String appId, String secret);

    record Outcome(boolean ok, String message) {
    }
}