package cn.tolim.brainid.core.identity.repository;

import java.util.List;

import cn.tolim.brainid.core.identity.domain.AccountStatus;

public record AccountSearch(
        List<Long> accountIds,
        String loginName,
        String displayName,
        String displayNameContains,
        AccountStatus status,
        long offset,
        int limit) {

    public static final int MAX_LIMIT = 200;

    public AccountSearch {
        if (accountIds == null) {
            throw new IllegalArgumentException("accountIds must not be null");
        }
        accountIds = List.copyOf(accountIds);
        if (offset < 0) {
            throw new IllegalArgumentException("offset must not be negative: " + offset);
        }
        if (limit < 1 || limit > MAX_LIMIT) {
            throw new IllegalArgumentException("limit must be between 1 and " + MAX_LIMIT + ": " + limit);
        }
        requireText(loginName, "loginName");
        requireText(displayName, "displayName");
        requireText(displayNameContains, "displayNameContains");
        if (displayName != null && displayNameContains != null) {
            throw new IllegalArgumentException("displayName and displayNameContains are mutually exclusive");
        }
    }

    public static AccountSearch of(List<Long> accountIds, long offset, int limit) {
        return new AccountSearch(accountIds, null, null, null, null, offset, limit);
    }

    private static void requireText(String value, String field) {
        if (value != null && value.isBlank()) {
            throw new IllegalArgumentException(field + " must not be blank when present");
        }
    }
}