package cn.tolim.brainid.authentication.mfa.repository;

import java.time.Instant;

import cn.tolim.brainid.authentication.mfa.domain.RecoveryCode;

public interface RecoveryCodeRepository {

    RecoveryCode create(long accountId, String codeHash, Instant createdAt);

    boolean markUsed(long accountId, String codeHash, Instant usedAt);

    long countUnused(long accountId);

    int deleteByAccountId(long accountId);
}