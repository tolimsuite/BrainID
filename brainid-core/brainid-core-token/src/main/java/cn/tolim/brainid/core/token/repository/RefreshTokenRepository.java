package cn.tolim.brainid.core.token.repository;

import java.time.Instant;
import java.util.List;
import java.util.Optional;

import cn.tolim.brainid.core.token.domain.RefreshToken;

public interface RefreshTokenRepository {

    RefreshToken create(NewRefreshToken token);

    Optional<RefreshToken> findByTokenHash(String tokenHash);

    boolean markUsed(long id, Instant usedAt);

    int revokeFamily(String familyId, Instant revokedAt);

    int revokeSubject(String subjectId, Instant revokedAt);

    List<RefreshToken> findActiveBySubject(String subjectId, Instant now);

    List<RefreshToken> findActiveByFamily(String familyId, Instant now);
}