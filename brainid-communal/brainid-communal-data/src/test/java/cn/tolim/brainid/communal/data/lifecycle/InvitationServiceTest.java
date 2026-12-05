package cn.tolim.brainid.communal.data.lifecycle;

import cn.tolim.brainid.communal.core.error.ConflictException;
import cn.tolim.brainid.communal.core.error.NotFoundException;
import cn.tolim.brainid.communal.core.error.ValidationException;
import org.junit.jupiter.api.Test;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.ZoneId;
import java.time.ZoneOffset;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class InvitationServiceTest {

    private static final Instant NOW = Instant.parse("2026-01-05T09:00:00Z");

    private final FakeInvitationStore store = new FakeInvitationStore();
    private final MutableClock clock = new MutableClock(NOW);
    private final InvitationService service = new InvitationService(store, clock, 72);

    @Test
    void storesOnlyTheHashOfTheIssuedToken() {
        IssuedInvitation issued = service.create(
                "inst-1", "Alice@Example.com", "org-1", null, "admin");

        Invitation stored = store.invitations.get(issued.invitation().id());
        assertThat(stored.tokenHash())
                .hasSize(64)
                .isEqualTo(sha256(issued.token()))
                .isNotEqualTo(issued.token());
        assertThat(stored.email()).isEqualTo("alice@example.com");
        assertThat(stored.status()).isEqualTo(InvitationStatus.PENDING);
        assertThat(stored.invitedBy()).isEqualTo("admin");
    }

    @Test
    void appliesTheDefaultExpiryWhenNoTtlIsGiven() {
        IssuedInvitation issued = service.create(
                "inst-1", "alice@example.com", "org-1", null, "admin");

        assertThat(issued.invitation().expires()).isEqualTo(NOW.plus(Duration.ofHours(72)));
    }

    @Test
    void appliesTheRequestedExpiry() {
        IssuedInvitation issued = service.create(
                "inst-1", "alice@example.com", "org-1", 4, "admin");

        assertThat(issued.invitation().expires()).isEqualTo(NOW.plus(Duration.ofHours(4)));
    }

    @Test
    void rejectsASecondPendingInvitationForTheSameEmailAndOrganization() {
        service.create("inst-1", "alice@example.com", "org-1", null, "admin");

        assertThatThrownBy(() -> service.create(
                "inst-1", "alice@example.com", "org-1", null, "admin"))
                .isInstanceOf(ConflictException.class)
                .hasMessageContaining("alice@example.com");
    }

    @Test
    void claimsAPendingInvitationExactlyOnce() {
        IssuedInvitation issued = service.create(
                "inst-1", "alice@example.com", "org-1", null, "admin");

        Invitation claimed = service.claim(issued.token());

        assertThat(claimed.status()).isEqualTo(InvitationStatus.PENDING);
        assertThat(store.invitations.get(claimed.id()).status())
                .isEqualTo(InvitationStatus.ACCEPTED);
        assertThat(store.invitations.get(claimed.id()).acceptedDate()).isEqualTo(NOW);
        assertThatThrownBy(() -> service.claim(issued.token()))
                .isInstanceOf(ValidationException.class)
                .hasMessageContaining("invalid or has expired");
    }

    @Test
    void rejectsAClaimAfterTheInvitationExpired() {
        IssuedInvitation issued = service.create(
                "inst-1", "alice@example.com", "org-1", 1, "admin");
        clock.advance(Duration.ofHours(2));

        assertThatThrownBy(() -> service.claim(issued.token()))
                .isInstanceOf(ValidationException.class)
                .hasMessageContaining("invalid or has expired");
    }

    @Test
    void revokesAPendingInvitation() {
        IssuedInvitation issued = service.create(
                "inst-1", "alice@example.com", "org-1", null, "admin");

        service.revoke(issued.invitation().id(), "inst-1");

        assertThat(store.invitations.get(issued.invitation().id()).status())
                .isEqualTo(InvitationStatus.REVOKED);
    }

    @Test
    void rejectsRevokingAnAcceptedInvitation() {
        IssuedInvitation issued = service.create(
                "inst-1", "alice@example.com", "org-1", null, "admin");
        service.claim(issued.token());

        assertThatThrownBy(() -> service.revoke(issued.invitation().id(), "inst-1"))
                .isInstanceOf(ConflictException.class)
                .hasMessageContaining("pending");
    }

    @Test
    void reportsUnknownInvitationsAsNotFoundWhenRevoking() {
        assertThatThrownBy(() -> service.revoke("missing", "inst-1"))
                .isInstanceOf(NotFoundException.class)
                .hasMessageContaining("missing");
    }

    @Test
    void doesNotResolveUnknownOrExpiredTokens() {
        IssuedInvitation issued = service.create(
                "inst-1", "alice@example.com", "org-1", 1, "admin");
        clock.advance(Duration.ofHours(2));

        assertThat(service.findByToken("unknown")).isEmpty();
        Invitation expired = service.findByToken(issued.token()).orElseThrow();
        assertThat(service.isUsable(expired)).isFalse();
    }

    private static String sha256(String value) {
        return InvitationTokens.sha256Hex(value);
    }

    private static final class MutableClock extends Clock {

        private Instant instant;

        private MutableClock(Instant instant) {
            this.instant = instant;
        }

        void advance(Duration duration) {
            this.instant = instant.plus(duration);
        }

        @Override
        public ZoneId getZone() {
            return ZoneOffset.UTC;
        }

        @Override
        public Clock withZone(ZoneId zone) {
            return this;
        }

        @Override
        public Instant instant() {
            return instant;
        }
    }

    private static final class FakeInvitationStore implements InvitationStore {

        private final Map<String, Invitation> invitations = new LinkedHashMap<>();

        @Override
        public void insert(Invitation invitation) {
            invitations.put(invitation.id(), invitation);
        }

        @Override
        public Optional<Invitation> findById(String id, String instId) {
            return Optional.ofNullable(invitations.get(id))
                    .filter(invitation -> invitation.instId().equals(instId));
        }

        @Override
        public Optional<Invitation> findByTokenHash(String tokenHash) {
            return invitations.values().stream()
                    .filter(invitation -> invitation.tokenHash().equals(tokenHash))
                    .findFirst();
        }

        @Override
        public boolean existsPending(String instId, String email, String orgId, Instant now) {
            return invitations.values().stream().anyMatch(invitation ->
                    invitation.instId().equals(instId)
                            && invitation.email().equals(email)
                            && Objects.equals(invitation.orgId(), orgId)
                            && invitation.status() == InvitationStatus.PENDING
                            && invitation.expires().isAfter(now));
        }

        @Override
        public List<Invitation> page(String instId, String status, String email,
                                     int offset, int limit) {
            return invitations.values().stream()
                    .filter(invitation -> invitation.instId().equals(instId))
                    .filter(invitation -> status == null || invitation.status().name().equals(status))
                    .filter(invitation -> email == null || invitation.email().equals(email))
                    .skip(offset)
                    .limit(limit)
                    .toList();
        }

        @Override
        public long count(String instId, String status, String email) {
            return page(instId, status, email, 0, Integer.MAX_VALUE).size();
        }

        @Override
        public boolean markAccepted(String id, Instant acceptedAt) {
            Invitation invitation = invitations.get(id);
            if (invitation == null
                    || invitation.status() != InvitationStatus.PENDING
                    || !invitation.expires().isAfter(acceptedAt)) {
                return false;
            }
            invitations.put(id, new Invitation(
                    invitation.id(),
                    invitation.instId(),
                    invitation.orgId(),
                    invitation.email(),
                    invitation.tokenHash(),
                    InvitationStatus.ACCEPTED,
                    invitation.expires(),
                    invitation.invitedBy(),
                    invitation.createdDate(),
                    acceptedAt));
            return true;
        }

        @Override
        public boolean markRevoked(String id, String instId) {
            Invitation invitation = invitations.get(id);
            if (invitation == null
                    || !invitation.instId().equals(instId)
                    || invitation.status() != InvitationStatus.PENDING) {
                return false;
            }
            invitations.put(id, new Invitation(
                    invitation.id(),
                    invitation.instId(),
                    invitation.orgId(),
                    invitation.email(),
                    invitation.tokenHash(),
                    InvitationStatus.REVOKED,
                    invitation.expires(),
                    invitation.invitedBy(),
                    invitation.createdDate(),
                    invitation.acceptedDate()));
            return true;
        }
    }
}