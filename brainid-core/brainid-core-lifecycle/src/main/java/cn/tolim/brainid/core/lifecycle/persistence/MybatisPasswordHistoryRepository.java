package cn.tolim.brainid.core.lifecycle.persistence;

import java.time.Instant;
import java.util.List;

import cn.tolim.brainid.core.lifecycle.domain.PasswordHistoryEntry;
import cn.tolim.brainid.core.lifecycle.repository.PasswordHistoryRepository;

public final class MybatisPasswordHistoryRepository implements PasswordHistoryRepository {

    private final PasswordHistoryMapper passwordHistory;

    public MybatisPasswordHistoryRepository(PasswordHistoryMapper passwordHistory) {
        this.passwordHistory = passwordHistory;
    }

    @Override
    public PasswordHistoryEntry append(long accountId, String passwordHash, Instant createdAt) {
        PasswordHistoryEntity entity = new PasswordHistoryEntity();
        entity.setAccountId(accountId);
        entity.setPasswordHash(passwordHash);
        entity.setCreatedAt(createdAt);
        passwordHistory.insert(entity);
        return new PasswordHistoryEntry(
                entity.getId(), entity.getAccountId(), entity.getPasswordHash(), entity.getCreatedAt());
    }

    @Override
    public List<PasswordHistoryEntry> recent(long accountId, int limit) {
        return passwordHistory.findRecent(accountId, limit).stream()
                .map(MybatisPasswordHistoryRepository::toEntry)
                .toList();
    }

    @Override
    public int trim(long accountId, int keep) {
        return passwordHistory.trimToNewest(accountId, keep);
    }

    private static PasswordHistoryEntry toEntry(PasswordHistoryEntity entity) {
        return new PasswordHistoryEntry(
                entity.getId(), entity.getAccountId(), entity.getPasswordHash(), entity.getCreatedAt());
    }
}