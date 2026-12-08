package cn.tolim.brainid.core.lifecycle.persistence;

import java.time.Instant;
import java.util.Optional;

import cn.tolim.brainid.core.lifecycle.domain.Invitation;
import cn.tolim.brainid.core.lifecycle.domain.InvitationStatus;
import cn.tolim.brainid.core.lifecycle.repository.InvitationRepository;
import com.baomidou.mybatisplus.core.toolkit.Wrappers;

public final class MybatisInvitationRepository implements InvitationRepository {

    private final InvitationMapper invitations;

    public MybatisInvitationRepository(InvitationMapper invitations) {
        this.invitations = invitations;
    }

    @Override
    public Invitation create(long accountId, String email, String tokenHash, Instant expiresAt, Instant createdAt) {
        InvitationEntity entity = new InvitationEntity();
        entity.setAccountId(accountId);
        entity.setEmail(email);
        entity.setTokenHash(tokenHash);
        entity.setExpiresAt(expiresAt);
        entity.setStatus(InvitationStatus.ACTIVE.name());
        entity.setVersion(0);
        entity.setCreatedAt(createdAt);
        entity.setUpdatedAt(createdAt);
        invitations.insert(entity);
        return toInvitation(entity);
    }

    @Override
    public Optional<Invitation> findByTokenHash(String tokenHash) {
        InvitationEntity entity = invitations.selectOne(Wrappers.<InvitationEntity>lambdaQuery()
                .eq(InvitationEntity::getTokenHash, tokenHash));
        return Optional.ofNullable(entity).map(MybatisInvitationRepository::toInvitation);
    }

    @Override
    public boolean markUsed(long invitationId, Instant usedAt) {
        return invitations.markUsed(invitationId, usedAt) == 1;
    }

    @Override
    public int purgeExpired(Instant now) {
        return invitations.purgeExpired(now);
    }

    private static Invitation toInvitation(InvitationEntity entity) {
        return new Invitation(
                entity.getId(),
                entity.getAccountId(),
                entity.getEmail(),
                entity.getTokenHash(),
                entity.getExpiresAt(),
                entity.getUsedAt(),
                InvitationStatus.valueOf(entity.getStatus()),
                entity.getVersion(),
                entity.getCreatedAt(),
                entity.getUpdatedAt());
    }
}