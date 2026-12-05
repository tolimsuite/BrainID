package cn.tolim.brainid.communal.data.syncclient;

public record ScimConnectionTestResult(boolean reachable, int statusCode, String message) {
}