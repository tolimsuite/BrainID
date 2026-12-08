package cn.tolim.brainid.mgt.dashboard.web;

import java.time.Instant;

public record RecentLogin(String accountName, String method, Instant occurredAt) {
}