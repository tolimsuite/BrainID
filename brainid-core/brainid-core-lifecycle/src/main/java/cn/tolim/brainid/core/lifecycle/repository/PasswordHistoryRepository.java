package cn.tolim.brainid.core.lifecycle.repository;

import java.time.Instant;
import java.util.List;

import cn.tolim.brainid.core.lifecycle.domain.PasswordHistoryEntry;

public interface PasswordHistoryRepository {

    PasswordHistoryEntry append(long accountId, String passwordHash, Instant createdAt);

    List<PasswordHistoryEntry> recent(long accountId, int limit);

    int trim(long accountId, int keep);
}