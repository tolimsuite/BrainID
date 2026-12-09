package cn.tolim.brainid.core.token.persistence;

import java.time.Instant;
import java.util.List;
import java.util.Optional;

import cn.tolim.brainid.communal.core.error.ConflictException;
import cn.tolim.brainid.communal.core.error.NotFoundException;
import cn.tolim.brainid.communal.data.sql.SqlStateErrors;
import cn.tolim.brainid.core.token.domain.PersonalAccessToken;
import cn.tolim.brainid.core.token.error.TokenErrorCodes;
import cn.tolim.brainid.core.token.repository.NewPersonalAccessToken;
import cn.tolim.brainid.core.token.repository.PersonalAccessTokenRepository;
import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import org.apache.ibatis.exceptions.PersistenceException;
import org.springframework.dao.DataIntegrityViolationException;

public final class MybatisPersonalAccessTokenRepository implements PersonalAccessTokenRepository {

    private final PersonalAccessTokenMapper personalAccessTokens;

    public MybatisPersonalAccessTokenRepository(PersonalAccessTokenMapper personalAccessTokens) {
        this.personalAccessTokens = personalAccessTokens;
    }

    @Override
    public PersonalAccessToken create(NewPersonalAccessToken token) {
        PersonalAccessTokenEntity entity = new PersonalAccessTokenEntity();
        entity.setAccountId(token.accountId());
        entity.setName(token.name());
        entity.setTokenHash(token.tokenHash());
        entity.setScopes(token.scopes());
        entity.setExpiresAt(token.expiresAt());
        entity.setVersion(0);
        entity.setCreatedAt(token.createdAt());
        try {
            personalAccessTokens.insert(entity);
        } catch (DataIntegrityViolationException | PersistenceException e) {
            throw translateInsertFailure(e, token.accountId());
        }
        return toToken(entity);
    }

    @Override
    public Optional<PersonalAccessToken> findByTokenHash(String tokenHash) {
        PersonalAccessTokenEntity entity = personalAccessTokens.selectOne(
                Wrappers.<PersonalAccessTokenEntity>lambdaQuery()
                        .eq(PersonalAccessTokenEntity::getTokenHash, tokenHash));
        return Optional.ofNullable(entity).map(MybatisPersonalAccessTokenRepository::toToken);
    }

    @Override
    public List<PersonalAccessToken> findByAccount(long accountId) {
        return personalAccessTokens.selectList(Wrappers.<PersonalAccessTokenEntity>lambdaQuery()
                        .eq(PersonalAccessTokenEntity::getAccountId, accountId)
                        .orderByDesc(PersonalAccessTokenEntity::getCreatedAt))
                .stream()
                .map(MybatisPersonalAccessTokenRepository::toToken)
                .toList();
    }

    @Override
    public boolean revoke(long accountId, long tokenId, Instant revokedAt) {
        if (personalAccessTokens.revoke(accountId, tokenId, revokedAt) == 1) {
            return true;
        }
        return personalAccessTokens.selectCount(Wrappers.<PersonalAccessTokenEntity>lambdaQuery()
                .eq(PersonalAccessTokenEntity::getId, tokenId)
                .eq(PersonalAccessTokenEntity::getAccountId, accountId)) > 0;
    }

    @Override
    public void touchLastUsed(long tokenId, Instant usedAt) {
        if (personalAccessTokens.touchLastUsed(tokenId, usedAt) != 1) {
            throw new IllegalStateException("personal access token row is missing: " + tokenId);
        }
    }

    private static RuntimeException translateInsertFailure(RuntimeException error, long accountId) {
        if (SqlStateErrors.isForeignKeyViolation(error)) {
            return new NotFoundException(TokenErrorCodes.PAT_ACCOUNT_NOT_FOUND, "account not found: " + accountId);
        }
        if (SqlStateErrors.isUniqueViolation(error)) {
            return new ConflictException(
                    TokenErrorCodes.TOKEN_DUPLICATE, "personal access token hash is already stored");
        }
        return error;
    }

    private static PersonalAccessToken toToken(PersonalAccessTokenEntity entity) {
        return new PersonalAccessToken(
                entity.getId(),
                entity.getAccountId(),
                entity.getName(),
                entity.getTokenHash(),
                entity.getScopes() == null ? List.of() : entity.getScopes(),
                entity.getExpiresAt(),
                entity.getLastUsedAt(),
                entity.getRevokedAt(),
                entity.getVersion(),
                entity.getCreatedAt());
    }
}