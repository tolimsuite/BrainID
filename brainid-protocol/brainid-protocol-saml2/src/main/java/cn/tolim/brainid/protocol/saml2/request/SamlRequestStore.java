package cn.tolim.brainid.protocol.saml2.request;

import java.time.Clock;
import java.time.Instant;
import java.util.Objects;

import cn.tolim.brainid.protocol.saml2.config.SamlProperties;
import cn.tolim.brainid.protocol.saml2.error.SamlErrorCodes;
import cn.tolim.brainid.protocol.saml2.error.SamlRequestException;
import cn.tolim.brainid.protocol.saml2.error.SamlStatus;
import cn.tolim.brainid.protocol.saml2.service.SamlClient;

public final class SamlRequestStore {

    private final SamlRequestRepository repository;
    private final SamlProperties properties;
    private final Clock clock;

    public SamlRequestStore(SamlRequestRepository repository, SamlProperties properties, Clock clock) {
        this.repository = Objects.requireNonNull(repository, "repository must not be null");
        this.properties = Objects.requireNonNull(properties, "properties must not be null");
        this.clock = Objects.requireNonNull(clock, "clock must not be null");
    }

    public void register(SamlAuthnRequest request, SamlClient client, String relayState) {
        Instant now = clock.instant();
        repository.saveIfAbsent(new SamlRequestRecord(
                request.id(),
                client.clientId(),
                relayState,
                request.issueInstant().plus(properties.requestTtl()),
                now,
                null));
    }

    public SamlRequestRecord resume(String requestId) {
        SamlRequestRecord record = repository.find(requestId).orElseThrow(SamlRequestStore::unknown);
        if (record.consumedAt() != null) {
            throw replayed();
        }
        if (!record.expiresAt().isAfter(clock.instant())) {
            throw expired();
        }
        return record;
    }

    public void consume(String requestId) {
        if (repository.consume(requestId, clock.instant())) {
            return;
        }
        SamlRequestRecord record = repository.find(requestId).orElseThrow(SamlRequestStore::unknown);
        throw record.consumedAt() != null ? replayed() : expired();
    }

    // A received logout request is claimed and consumed at once so a replayed message is rejected.
    public void claimLogout(String requestId, SamlClient client, String relayState) {
        Instant now = clock.instant();
        boolean claimed = repository.insert(new SamlRequestRecord(
                requestId, client.clientId(), relayState, now.plus(properties.requestTtl()), now, now));
        if (!claimed) {
            throw replayed();
        }
    }

    public void registerLogout(String requestId, SamlClient client, String relayState) {
        Instant now = clock.instant();
        boolean registered = repository.insert(new SamlRequestRecord(
                requestId, client.clientId(), relayState, now.plus(properties.requestTtl()), now, null));
        if (!registered) {
            throw replayed();
        }
    }

    public void completeLogout(SamlClient client, String requestId) {
        SamlRequestRecord record = resume(requestId);
        if (record.clientId() != client.clientId()) {
            throw new SamlRequestException(
                    SamlErrorCodes.REQUEST_INVALID,
                    SamlStatus.REQUESTER,
                    "SAML logout response does not answer a request of this service provider");
        }
        consume(requestId);
    }

    private static SamlRequestException unknown() {
        return new SamlRequestException(
                SamlErrorCodes.REQUEST_UNKNOWN, SamlStatus.REQUESTER, "unknown SAML request");
    }

    private static SamlRequestException replayed() {
        return new SamlRequestException(
                SamlErrorCodes.REQUEST_REPLAYED, SamlStatus.REQUESTER, "SAML request has already been used");
    }

    private static SamlRequestException expired() {
        return new SamlRequestException(
                SamlErrorCodes.REQUEST_EXPIRED, SamlStatus.REQUESTER, "SAML request has expired");
    }
}