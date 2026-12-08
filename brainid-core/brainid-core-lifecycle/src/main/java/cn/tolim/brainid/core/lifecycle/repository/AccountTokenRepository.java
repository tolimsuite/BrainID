package cn.tolim.brainid.core.lifecycle.repository;

import java.time.Instant;
import java.util.Optional;

import cn.tolim.brainid.core.lifecycle.domain.AccountToken;
import cn.tolim.brainid.core.lifecycle.domain.TokenPurpose;

public interface AccountTokenRepository {

    AccountToken create(long accountId, TokenPurpose purpose, String tokenHash, Instant expiresAt, Instant createdAt);

    Optional<AccountToken> findByHashAndPurpose(String tokenHash, TokenPurpose purpose);

    boolean markUsed(long tokenId, Instant usedAt);

    int purgeExpired(Instant now);
}