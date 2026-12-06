package cn.tolim.brainid.sso.accounts;

import jakarta.validation.constraints.NotBlank;

import java.util.List;

public final class AccountViews {

    private AccountViews() {
    }

    public record Accounts(List<Account> accounts) {
    }

    public record Account(
            String sessionId,
            String userId,
            String username,
            String displayName,
            String instId,
            boolean active,
            long loginEpochMillis) {
    }

    public record SwitchRequest(@NotBlank String sessionId) {
    }

    public record RemoveRequest(@NotBlank String sessionId) {
    }
}