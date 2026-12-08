package cn.tolim.brainid.protocol.oidc.claims;

import java.util.LinkedHashMap;
import java.util.Map;

import cn.tolim.brainid.core.identity.domain.Account;
import cn.tolim.brainid.core.identity.domain.AccountStatus;
import cn.tolim.brainid.core.identity.repository.LocalIdentityRepository;
import cn.tolim.brainid.protocol.oauth2.oidc.OidcClaimsProvider;

public final class LocalAccountClaimsProvider implements OidcClaimsProvider {

    private final LocalIdentityRepository accounts;

    public LocalAccountClaimsProvider(LocalIdentityRepository accounts) {
        this.accounts = accounts;
    }

    @Override
    public Map<String, Object> claims(String subjectId) {
        long accountId;
        try {
            accountId = Long.parseLong(subjectId);
        } catch (NumberFormatException e) {
            return Map.of();
        }
        return this.accounts.findAccount(accountId)
                .filter(account -> account.status() == AccountStatus.ACTIVE)
                .map(LocalAccountClaimsProvider::claimsFor)
                .orElseGet(Map::of);
    }

    private static Map<String, Object> claimsFor(Account account) {
        Map<String, Object> claims = new LinkedHashMap<>();
        claims.put("preferred_username", account.loginName());
        if (account.displayName() != null) {
            claims.put("name", account.displayName());
        }
        claims.put("updated_at", account.updatedAt().getEpochSecond());
        claims.put("account_id", Long.toString(account.id()));
        return Map.copyOf(claims);
    }
}