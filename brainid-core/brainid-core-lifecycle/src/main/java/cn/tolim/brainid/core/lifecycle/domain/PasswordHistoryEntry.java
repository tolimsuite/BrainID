package cn.tolim.brainid.core.lifecycle.domain;

import java.time.Instant;

public record PasswordHistoryEntry(long id, long accountId, String passwordHash, Instant createdAt) {
}