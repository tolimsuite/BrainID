package cn.tolim.brainid.communal.data.lifecycle;

import cn.tolim.brainid.communal.core.error.ConflictException;
import cn.tolim.brainid.communal.core.error.NotFoundException;
import cn.tolim.brainid.communal.core.error.ValidationException;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;

import java.time.Clock;
import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.List;
import java.util.Locale;
import java.util.Optional;
import java.util.UUID;

@Service
public class InvitationService {

    private final InvitationStore store;
    private final Clock clock;
    private final int defaultTtlHours;

    public InvitationService(InvitationStore store,
                             Clock clock,
                             @Value("${brainid.invitation.ttl-hours:72}") int defaultTtlHours) {
        this.store = store;
        this.clock = clock;
        this.defaultTtlHours = defaultTtlHours;
    }

    public IssuedInvitation create(String instId, String email, String orgId, Integer ttlHours,
                                   String invitedBy) {
        String normalizedEmail = email.trim().toLowerCase(Locale.ROOT);
        Instant now = clock.instant();
        if (store.existsPending(instId, normalizedEmail, orgId, now)) {
            throw new ConflictException("INVITATION_ALREADY_PENDING",
                    "A pending invitation already exists for " + normalizedEmail);
        }
        int hours = ttlHours == null ? defaultTtlHours : ttlHours;
        String token = InvitationTokens.generate();
        Invitation invitation = new Invitation(
                UUID.randomUUID().toString(),
                instId,
                orgId,
                normalizedEmail,
                InvitationTokens.sha256Hex(token),
                InvitationStatus.PENDING,
                now.plus(hours, ChronoUnit.HOURS),
                invitedBy,
                now,
                null);
        store.insert(invitation);
        return new IssuedInvitation(invitation, token);
    }

    public Optional<Invitation> findByToken(String token) {
        if (token == null || token.isBlank()) {
            return Optional.empty();
        }
        return store.findByTokenHash(InvitationTokens.sha256Hex(token));
    }

    public List<Invitation> page(String instId, InvitationStatus status, String email,
                                 int offset, int limit) {
        String statusFilter = status == null ? null : status.name();
        return store.page(instId, statusFilter, email, offset, limit);
    }

    public long count(String instId, InvitationStatus status, String email) {
        return store.count(instId, status == null ? null : status.name(), email);
    }

    public boolean isUsable(Invitation invitation) {
        return invitation.status() == InvitationStatus.PENDING
                && clock.instant().isBefore(invitation.expires());
    }

    public Invitation claim(String token) {
        Invitation invitation = findByToken(token)
                .filter(this::isUsable)
                .orElseThrow(() -> new ValidationException("INVITATION_INVALID",
                        "The invitation token is invalid or has expired"));
        if (!store.markAccepted(invitation.id(), clock.instant())) {
            throw new ValidationException("INVITATION_ALREADY_USED",
                    "The invitation has already been used");
        }
        return invitation;
    }

    public void revoke(String id, String instId) {
        Invitation invitation = store.findById(id, instId)
                .orElseThrow(() -> new NotFoundException("INVITATION_NOT_FOUND",
                        "Invitation was not found: " + id));
        if (invitation.status() != InvitationStatus.PENDING
                || !store.markRevoked(id, instId)) {
            throw new ConflictException("INVITATION_NOT_PENDING",
                    "Only pending invitations can be revoked: " + id);
        }
    }
}