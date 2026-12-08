package cn.tolim.brainid.protocol.cas.service;

import static org.assertj.core.api.Assertions.assertThat;

import java.time.Duration;
import java.time.Instant;

import cn.tolim.brainid.communal.crypto.facade.CryptoFacade;
import cn.tolim.brainid.protocol.cas.FakeCasServiceCatalog;
import cn.tolim.brainid.protocol.cas.InMemoryCache;
import cn.tolim.brainid.protocol.cas.MutableClock;
import cn.tolim.brainid.protocol.cas.domain.CasServiceUrl;
import cn.tolim.brainid.protocol.cas.domain.CasValidationResult;
import cn.tolim.brainid.protocol.cas.error.CasErrorCode;
import cn.tolim.brainid.protocol.core.domain.ProtocolSubject;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

class CasValidationServiceTest {

    private static final String SERVICE_URL = "https://app.example.com/callback?tenant=acme";
    private static final Duration TICKET_TTL = Duration.ofMinutes(10);
    private static final Duration SERVICE_TICKET_TTL = Duration.ofMinutes(2);
    private static final ProtocolSubject ALICE = new ProtocolSubject(42L, "acme", "alice", "Alice");

    private final InMemoryCache cache = new InMemoryCache();
    private final MutableClock clock = new MutableClock(Instant.parse("2026-01-01T00:00:00Z"));
    private final FakeCasServiceCatalog catalog = new FakeCasServiceCatalog();

    private CryptoFacade crypto;
    private CasTicketService tickets;
    private CasValidationService validation;

    @BeforeEach
    void setUp() {
        crypto = CryptoFacade.create();
        catalog.register(SERVICE_URL);
        tickets = new CasTicketService(cache, crypto, TICKET_TTL, SERVICE_TICKET_TTL, clock);
        validation = new CasValidationService(tickets, catalog);
    }

    @AfterEach
    void tearDown() {
        crypto.close();
    }

    @Test
    void exchangesATicketForTheAuthenticatedSubject() {
        String ticket = issueTicket();

        assertThat(validation.validate(SERVICE_URL, ticket, false))
                .isEqualTo(new CasValidationResult.Success(ALICE));
    }

    @Test
    void rejectsAMissingService() {
        assertThat(validation.validate(null, issueTicket(), false)).isEqualTo(
                new CasValidationResult.Failure(
                        CasErrorCode.INVALID_REQUEST,
                        "service parameter is required and must be an absolute http(s) URL without a fragment"));
    }

    @Test
    void rejectsAMissingTicket() {
        assertThat(validation.validate(SERVICE_URL, " ", false)).isEqualTo(
                new CasValidationResult.Failure(CasErrorCode.INVALID_REQUEST, "ticket parameter is required"));
    }

    @Test
    void rejectsATicketWithAnInvalidFormat() {
        assertThat(validation.validate(SERVICE_URL, "TGT-1", false)).isEqualTo(
                new CasValidationResult.Failure(
                        CasErrorCode.INVALID_TICKET_SPEC, "ticket does not match the expected format"));
    }

    @Test
    void keepsTheTicketUsableWhenTheServiceIsNotRegistered() {
        String ticket = issueTicket();

        assertThat(validation.validate("https://evil.example.com/callback", ticket, false))
                .isEqualTo(new CasValidationResult.Failure(CasErrorCode.INVALID_SERVICE, "service is not registered"));
        assertThat(validation.validate(SERVICE_URL, ticket, false))
                .isEqualTo(new CasValidationResult.Success(ALICE));
    }

    @Test
    void keepsTheTicketUsableWhenAProxyGrantingTicketIsRequested() {
        String ticket = issueTicket();

        assertThat(validation.validate(SERVICE_URL, ticket, true)).isEqualTo(
                new CasValidationResult.Failure(
                        CasErrorCode.INVALID_PROXY_CALLBACK, "proxy granting tickets are not supported"));
        assertThat(validation.validate(SERVICE_URL, ticket, false))
                .isEqualTo(new CasValidationResult.Success(ALICE));
    }

    @Test
    void burnsATicketPresentedForAnotherRegisteredService() {
        String other = "https://app.example.com/other";
        catalog.register(other);
        String ticket = issueTicket();

        assertThat(validation.validate(other, ticket, false)).isEqualTo(new CasValidationResult.Failure(
                CasErrorCode.INVALID_SERVICE, "ticket was issued for a different service"));
        assertThat(validation.validate(SERVICE_URL, ticket, false)).isEqualTo(
                new CasValidationResult.Failure(CasErrorCode.INVALID_TICKET, "ticket is not recognized"));
    }

    @Test
    void acceptsATicketOnlyOnce() {
        String ticket = issueTicket();
        validation.validate(SERVICE_URL, ticket, false);

        assertThat(validation.validate(SERVICE_URL, ticket, false)).isEqualTo(
                new CasValidationResult.Failure(CasErrorCode.INVALID_TICKET, "ticket is not recognized"));
    }

    @Test
    void rejectsAnExpiredTicket() {
        String ticket = issueTicket();
        clock.advance(SERVICE_TICKET_TTL);

        assertThat(validation.validate(SERVICE_URL, ticket, false)).isEqualTo(
                new CasValidationResult.Failure(CasErrorCode.INVALID_TICKET, "ticket has expired"));
    }

    private String issueTicket() {
        return tickets.issue(CasServiceUrl.parse(SERVICE_URL).orElseThrow(), ALICE);
    }
}