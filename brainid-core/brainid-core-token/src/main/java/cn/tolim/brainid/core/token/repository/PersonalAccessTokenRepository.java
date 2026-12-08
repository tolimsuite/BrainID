package cn.tolim.brainid.core.token.repository;

import java.time.Instant;
import java.util.List;
import java.util.Optional;

import cn.tolim.brainid.core.token.domain.PersonalAccessToken;

public interface PersonalAccessTokenRepository {

    PersonalAccessToken create(NewPersonalAccessToken token);

    Optional<PersonalAccessToken> findByTokenHash(String tokenHash);

    List<PersonalAccessToken> findByAccount(long accountId);

    boolean revoke(long accountId, long tokenId, Instant revokedAt);

    void touchLastUsed(long tokenId, Instant usedAt);
}