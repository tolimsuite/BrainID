package cn.tolim.brainid.mgt.dashboard.web;

import java.time.Instant;

public record RecentFailure(String accountName, String method, String reason, Instant occurredAt) {
}