package cn.tolim.brainid.protocol.cas.service;

import static org.assertj.core.api.Assertions.assertThat;

import java.time.Duration;
import java.time.Instant;

import cn.tolim.brainid.communal.cache.key.CacheKey;
import cn.tolim.brainid.communal.crypto.facade.CryptoFacade;
import cn.tolim.brainid.protocol.cas.InMemoryCache;
import cn.tolim.brainid.protocol.cas.MutableClock;
import cn.tolim.brainid.protocol.cas.domain.CasServiceUrl;
import cn.tolim.brainid.protocol.cas.domain.CasTicketId;
import cn.tolim.brainid.protocol.cas.domain.CasValidationResult;
import cn.tolim.brainid.protocol.cas.error.CasErrorCode;
import cn.tolim.brainid.protocol.core.domain.ProtocolSubject;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

class CasTicketServiceTest {

    private static final Duration TICKET_TTL = Duration.ofMinutes(10);
    private static final Duration SERVICE_TICKET_TTL = Duration.ofMinutes(2);
    private static final ProtocolSubject ALICE = new ProtocolSubject(42L, "acme", "alice", "Alice");

    private final InMemoryCache cache = new InMemoryCache();
    private final MutableClock clock = new MutableClock(Instant.parse("2026-01-01T00:00:00Z"));

    private CryptoFacade crypto;
    private CasTicketService tickets;
    private CasServiceUrl service;

    @BeforeEach
    void setUp() {
        crypto = CryptoFacade.create();
        tickets = new CasTicketService(cache, crypto, TICKET_TTL, SERVICE_TICKET_TTL, clock);
        service = CasServiceUrl.parse("https://app.example.com/callback?tenant=acme").orElseThrow();
    }

    @AfterEach
    void tearDown() {
        crypto.close();
    }

    @Test
    void issuesOpaqueTicketAndStoresOnlyItsDigest() {
        String rawTicket = tickets.issue(service, ALICE);

        assertThat(rawTicket).matches("ST-[A-Za-z0-9_-]{43}");
        CacheKey expectedKey = CacheKey.versioned(1, "cas", "service_ticket", crypto.digests().sha256Hex(rawTicket));
        assertThat(cache.keys()).containsExactly(expectedKey);
        assertThat(cache.keys()).extracting(CacheKey::value).noneMatch(key -> key.contains(rawTicket));
        assertThat(cache.recordedTtl(expectedKey)).contains(TICKET_TTL);
    }

    @Test
    void issuesDistinctTickets() {
        String first = tickets.issue(service, ALICE);
        String second = tickets.issue(service, ALICE);

        assertThat(first).isNotEqualTo(second);
    }

    @Test
    void acceptsIssuedTicketForBoundService() {
        String rawTicket = tickets.issue(service, ALICE);

        CasValidationResult result = tickets.consume(requireTicketId(rawTicket), service);

        assertThat(result).isEqualTo(new CasValidationResult.Success(ALICE));
    }

    @Test
    void rejectsReplayedTicket() {
        String rawTicket = tickets.issue(service, ALICE);
        tickets.consume(requireTicketId(rawTicket), service);

        CasValidationResult replay = tickets.consume(requireTicketId(rawTicket), service);

        assertThat(replay).isEqualTo(
                new CasValidationResult.Failure(CasErrorCode.INVALID_TICKET, "ticket is not recognized"));
    }

    @Test
    void rejectsTicketIssuedForAnotherService() {
        String rawTicket = tickets.issue(service, ALICE);
        CasServiceUrl other = CasServiceUrl.parse("https://app.example.com/other").orElseThrow();

        CasValidationResult mismatch = tickets.consume(requireTicketId(rawTicket), other);

        assertThat(mismatch).isEqualTo(new CasValidationResult.Failure(
                CasErrorCode.INVALID_SERVICE, "ticket was issued for a different service"));
        assertThat(tickets.consume(requireTicketId(rawTicket), service))
                .isEqualTo(new CasValidationResult.Failure(
                        CasErrorCode.INVALID_TICKET, "ticket is not recognized"));
    }

    @Test
    void rejectsExpiredTicket() {
        String rawTicket = tickets.issue(service, ALICE);
        clock.advance(SERVICE_TICKET_TTL.plusSeconds(1));

        CasValidationResult expired = tickets.consume(requireTicketId(rawTicket), service);

        assertThat(expired).isEqualTo(
                new CasValidationResult.Failure(CasErrorCode.INVALID_TICKET, "ticket has expired"));
    }

    @Test
    void acceptsTicketBeforeExpiry() {
        String rawTicket = tickets.issue(service, ALICE);
        clock.advance(SERVICE_TICKET_TTL.minusSeconds(1));

        assertThat(tickets.consume(requireTicketId(rawTicket), service))
                .isEqualTo(new CasValidationResult.Success(ALICE));
    }

    @Test
    void rejectsUnknownTicket() {
        CasTicketId unknown = CasTicketId.parse("ST-abcdefghijklmnopqrstuvwxyzABCDEFGHIJKLMNOPQ").orElseThrow();

        assertThat(tickets.consume(unknown, service)).isEqualTo(
                new CasValidationResult.Failure(CasErrorCode.INVALID_TICKET, "ticket is not recognized"));
    }

    @Test
    void rejectsATicketExactlyAtItsExpiry() {
        String rawTicket = tickets.issue(service, ALICE);
        clock.advance(SERVICE_TICKET_TTL);

        assertThat(tickets.consume(requireTicketId(rawTicket), service)).isEqualTo(
                new CasValidationResult.Failure(CasErrorCode.INVALID_TICKET, "ticket has expired"));
    }

    @Test
    void dropsTheTicketRecordAfterRedemption() {
        String rawTicket = tickets.issue(service, ALICE);
        CacheKey key = CacheKey.versioned(1, "cas", "service_ticket", crypto.digests().sha256Hex(rawTicket));

        tickets.consume(requireTicketId(rawTicket), service);

        assertThat(cache.exists(key)).isFalse();
        assertThat(cache.keys()).isEmpty();
    }

    @Test
    void comparesTheServiceUrlExactly() {
        String rawTicket = tickets.issue(service, ALICE);
        CasServiceUrl otherCase = CasServiceUrl.parse("https://APP.example.com/callback?tenant=acme").orElseThrow();

        assertThat(tickets.consume(requireTicketId(rawTicket), otherCase)).isEqualTo(
                new CasValidationResult.Failure(CasErrorCode.INVALID_SERVICE, "ticket was issued for a different service"));
    }

    @Test
    void ignoresServiceUrlSuffixes() {
        String rawTicket = tickets.issue(service, ALICE);
        CasServiceUrl trailingSlash = CasServiceUrl.parse("https://app.example.com/callback/?tenant=acme").orElseThrow();

        assertThat(tickets.consume(requireTicketId(rawTicket), trailingSlash)).isEqualTo(
                new CasValidationResult.Failure(CasErrorCode.INVALID_SERVICE, "ticket was issued for a different service"));
    }

    private static CasTicketId requireTicketId(String rawTicket) {
        return CasTicketId.parse(rawTicket).orElseThrow();
    }
}