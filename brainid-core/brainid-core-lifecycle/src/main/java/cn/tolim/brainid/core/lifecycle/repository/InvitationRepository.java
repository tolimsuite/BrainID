package cn.tolim.brainid.core.lifecycle.repository;

import java.time.Instant;
import java.util.Optional;

import cn.tolim.brainid.core.lifecycle.domain.Invitation;

public interface InvitationRepository {

    Invitation create(long accountId, String email, String tokenHash, Instant expiresAt, Instant createdAt);

    Optional<Invitation> findByTokenHash(String tokenHash);

    boolean markUsed(long invitationId, Instant usedAt);

    int purgeExpired(Instant now);
}