package cn.tolim.brainid.authentication.mfa.persistence;

import java.time.Instant;

import cn.tolim.brainid.authentication.mfa.domain.RecoveryCode;
import cn.tolim.brainid.authentication.mfa.repository.RecoveryCodeRepository;
import com.baomidou.mybatisplus.core.toolkit.Wrappers;

public final class MybatisRecoveryCodeRepository implements RecoveryCodeRepository {

    private final RecoveryCodeMapper recoveryCodes;

    public MybatisRecoveryCodeRepository(RecoveryCodeMapper recoveryCodes) {
        this.recoveryCodes = recoveryCodes;
    }

    @Override
    public RecoveryCode create(long accountId, String codeHash, Instant createdAt) {
        RecoveryCodeEntity entity = new RecoveryCodeEntity();
        entity.setAccountId(accountId);
        entity.setCodeHash(codeHash);
        entity.setVersion(0);
        entity.setCreatedAt(createdAt);
        recoveryCodes.insert(entity);
        return toRecoveryCode(entity);
    }

    @Override
    public boolean markUsed(long accountId, String codeHash, Instant usedAt) {
        return recoveryCodes.markUsed(accountId, codeHash, usedAt) == 1;
    }

    @Override
    public long countUnused(long accountId) {
        return recoveryCodes.selectCount(Wrappers.<RecoveryCodeEntity>lambdaQuery()
                .eq(RecoveryCodeEntity::getAccountId, accountId)
                .isNull(RecoveryCodeEntity::getUsedAt));
    }

    @Override
    public int deleteByAccountId(long accountId) {
        return recoveryCodes.deleteByAccountId(accountId);
    }

    private static RecoveryCode toRecoveryCode(RecoveryCodeEntity entity) {
        return new RecoveryCode(
                entity.getId(),
                entity.getAccountId(),
                entity.getCodeHash(),
                entity.getUsedAt(),
                entity.getVersion(),
                entity.getCreatedAt());
    }
}