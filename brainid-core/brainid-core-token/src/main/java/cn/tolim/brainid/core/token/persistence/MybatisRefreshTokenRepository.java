package cn.tolim.brainid.core.token.persistence;

import java.time.Instant;
import java.util.List;
import java.util.Optional;

import cn.tolim.brainid.communal.core.error.ConflictException;
import cn.tolim.brainid.communal.data.sql.SqlStateErrors;
import cn.tolim.brainid.core.token.domain.RefreshToken;
import cn.tolim.brainid.core.token.error.TokenErrorCodes;
import cn.tolim.brainid.core.token.repository.NewRefreshToken;
import cn.tolim.brainid.core.token.repository.RefreshTokenRepository;
import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import org.apache.ibatis.exceptions.PersistenceException;
import org.springframework.dao.DataIntegrityViolationException;

public final class MybatisRefreshTokenRepository implements RefreshTokenRepository {

    private final RefreshTokenMapper refreshTokens;

    public MybatisRefreshTokenRepository(RefreshTokenMapper refreshTokens) {
        this.refreshTokens = refreshTokens;
    }

    @Override
    public RefreshToken create(NewRefreshToken token) {
        RefreshTokenEntity entity = new RefreshTokenEntity();
        entity.setTokenHash(token.tokenHash());
        entity.setFamilyId(token.familyId());
        entity.setSubjectId(token.subjectId());
        entity.setClientId(token.clientId());
        entity.setScopes(token.scopes());
        entity.setExpiresAt(token.expiresAt());
        entity.setRotatedFromHash(token.rotatedFromHash());
        entity.setVersion(0);
        entity.setCreatedAt(token.createdAt());
        try {
            refreshTokens.insert(entity);
        } catch (DataIntegrityViolationException | PersistenceException e) {
            if (SqlStateErrors.isUniqueViolation(e)) {
                throw new ConflictException(TokenErrorCodes.TOKEN_DUPLICATE, "refresh token hash is already stored");
            }
            throw e;
        }
        return toToken(entity);
    }

    @Override
    public Optional<RefreshToken> findByTokenHash(String tokenHash) {
        RefreshTokenEntity entity = refreshTokens.selectOne(Wrappers.<RefreshTokenEntity>lambdaQuery()
                .eq(RefreshTokenEntity::getTokenHash, tokenHash));
        return Optional.ofNullable(entity).map(MybatisRefreshTokenRepository::toToken);
    }

    @Override
    public boolean markUsed(long id, Instant usedAt) {
        return refreshTokens.markUsed(id, usedAt) == 1;
    }

    @Override
    public int revokeFamily(String familyId, Instant revokedAt) {
        return refreshTokens.revokeFamily(familyId, revokedAt);
    }

    @Override
    public int revokeSubject(String subjectId, Instant revokedAt) {
        return refreshTokens.revokeSubject(subjectId, revokedAt);
    }

    @Override
    public List<RefreshToken> findActiveBySubject(String subjectId, Instant now) {
        return refreshTokens.selectList(Wrappers.<RefreshTokenEntity>lambdaQuery()
                        .eq(RefreshTokenEntity::getSubjectId, subjectId)
                        .isNull(RefreshTokenEntity::getUsedAt)
                        .isNull(RefreshTokenEntity::getRevokedAt)
                        .gt(RefreshTokenEntity::getExpiresAt, now)
                        .orderByDesc(RefreshTokenEntity::getCreatedAt))
                .stream()
                .map(MybatisRefreshTokenRepository::toToken)
                .toList();
    }

    @Override
    public List<RefreshToken> findActiveByFamily(String familyId, Instant now) {
        return refreshTokens.selectList(Wrappers.<RefreshTokenEntity>lambdaQuery()
                        .eq(RefreshTokenEntity::getFamilyId, familyId)
                        .isNull(RefreshTokenEntity::getUsedAt)
                        .isNull(RefreshTokenEntity::getRevokedAt)
                        .gt(RefreshTokenEntity::getExpiresAt, now)
                        .orderByDesc(RefreshTokenEntity::getCreatedAt))
                .stream()
                .map(MybatisRefreshTokenRepository::toToken)
                .toList();
    }

    private static RefreshToken toToken(RefreshTokenEntity entity) {
        return new RefreshToken(
                entity.getId(),
                entity.getTokenHash(),
                entity.getFamilyId(),
                entity.getSubjectId(),
                entity.getClientId(),
                entity.getScopes() == null ? List.of() : entity.getScopes(),
                entity.getExpiresAt(),
                entity.getRotatedFromHash(),
                entity.getUsedAt(),
                entity.getRevokedAt(),
                entity.getVersion(),
                entity.getCreatedAt());
    }
}