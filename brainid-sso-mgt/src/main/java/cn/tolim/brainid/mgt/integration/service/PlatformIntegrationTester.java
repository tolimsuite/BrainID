package cn.tolim.brainid.mgt.integration.service;

public interface PlatformIntegrationTester {

    Outcome test(String provider, String appId, String secret);

    record Outcome(boolean ok, String message) {
    }
}