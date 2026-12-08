package cn.tolim.brainid.core.lifecycle.persistence;

import java.time.Instant;
import java.util.Optional;

import cn.tolim.brainid.core.lifecycle.domain.AccountToken;
import cn.tolim.brainid.core.lifecycle.domain.TokenPurpose;
import cn.tolim.brainid.core.lifecycle.repository.AccountTokenRepository;
import com.baomidou.mybatisplus.core.toolkit.Wrappers;

public final class MybatisAccountTokenRepository implements AccountTokenRepository {

    private final AccountTokenMapper accountTokens;

    public MybatisAccountTokenRepository(AccountTokenMapper accountTokens) {
        this.accountTokens = accountTokens;
    }

    @Override
    public AccountToken create(
            long accountId, TokenPurpose purpose, String tokenHash, Instant expiresAt, Instant createdAt) {
        AccountTokenEntity entity = new AccountTokenEntity();
        entity.setAccountId(accountId);
        entity.setPurpose(purpose.name());
        entity.setTokenHash(tokenHash);
        entity.setExpiresAt(expiresAt);
        entity.setVersion(0);
        entity.setCreatedAt(createdAt);
        accountTokens.insert(entity);
        return toToken(entity);
    }

    @Override
    public Optional<AccountToken> findByHashAndPurpose(String tokenHash, TokenPurpose purpose) {
        AccountTokenEntity entity = accountTokens.selectOne(Wrappers.<AccountTokenEntity>lambdaQuery()
                .eq(AccountTokenEntity::getTokenHash, tokenHash)
                .eq(AccountTokenEntity::getPurpose, purpose.name()));
        return Optional.ofNullable(entity).map(MybatisAccountTokenRepository::toToken);
    }

    @Override
    public boolean markUsed(long tokenId, Instant usedAt) {
        return accountTokens.markUsed(tokenId, usedAt) == 1;
    }

    @Override
    public int purgeExpired(Instant now) {
        return accountTokens.purgeExpired(now);
    }

    private static AccountToken toToken(AccountTokenEntity entity) {
        return new AccountToken(
                entity.getId(),
                entity.getAccountId(),
                TokenPurpose.valueOf(entity.getPurpose()),
                entity.getTokenHash(),
                entity.getExpiresAt(),
                entity.getUsedAt(),
                entity.getVersion(),
                entity.getCreatedAt());
    }
}