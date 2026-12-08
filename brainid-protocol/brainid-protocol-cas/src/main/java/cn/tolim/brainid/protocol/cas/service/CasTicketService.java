package cn.tolim.brainid.protocol.cas.service;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.util.Optional;

import cn.tolim.brainid.communal.cache.key.CacheKey;
import cn.tolim.brainid.communal.cache.store.Cache;
import cn.tolim.brainid.communal.crypto.facade.CryptoFacade;
import cn.tolim.brainid.communal.logger.fields.LogFields;
import cn.tolim.brainid.protocol.cas.domain.CasServiceTicket;
import cn.tolim.brainid.protocol.cas.domain.CasServiceUrl;
import cn.tolim.brainid.protocol.cas.domain.CasTicketId;
import cn.tolim.brainid.protocol.cas.domain.CasValidationResult;
import cn.tolim.brainid.protocol.cas.error.CasErrorCode;
import cn.tolim.brainid.protocol.core.domain.ProtocolSubject;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

public final class CasTicketService {

    private static final Logger log = LoggerFactory.getLogger(CasTicketService.class);

    private static final int TICKET_BYTES = 32;
    private static final int SCHEMA_VERSION = 1;

    private final Cache cache;
    private final CryptoFacade crypto;
    private final Duration ticketTtl;
    private final Duration serviceTicketTtl;
    private final Clock clock;

    public CasTicketService(
            Cache cache, CryptoFacade crypto, Duration ticketTtl, Duration serviceTicketTtl, Clock clock) {
        this.cache = cache;
        this.crypto = crypto;
        this.ticketTtl = ticketTtl;
        this.serviceTicketTtl = serviceTicketTtl;
        this.clock = clock;
    }

    public String issue(CasServiceUrl service, ProtocolSubject subject) {
        Instant issuedAt = clock.instant();
        String rawTicket = CasTicketId.PREFIX + crypto.randomTokens().base64Url(TICKET_BYTES);
        CasServiceTicket ticket = new CasServiceTicket(
                service.uri().toString(), subject, issuedAt, issuedAt.plus(serviceTicketTtl));
        cache.put(cacheKey(rawTicket), ticket, ticketTtl);
        log.info("CAS service ticket issued {}", LogFields.of()
                .with("event", "cas_service_ticket_issued")
                .with("target", service.uri().getHost())
                .with("subjectId", subject.subjectId())
                .with("tenantId", subject.tenantId())
                .with("outcome", "granted")
                .text());
        return rawTicket;
    }

    public CasValidationResult consume(CasTicketId ticketId, CasServiceUrl service) {
        Optional<CasServiceTicket> stored = cache.getAndDelete(cacheKey(ticketId.value()), CasServiceTicket.class);
        if (stored.isEmpty()) {
            return reject(service, CasErrorCode.INVALID_TICKET, "ticket is not recognized");
        }
        CasServiceTicket ticket = stored.get();
        if (!ticket.serviceUrl().equals(service.uri().toString())) {
            return reject(service, CasErrorCode.INVALID_SERVICE, "ticket was issued for a different service");
        }
        if (!clock.instant().isBefore(ticket.expiresAt())) {
            return reject(service, CasErrorCode.INVALID_TICKET, "ticket has expired");
        }
        log.info("CAS service ticket accepted {}", LogFields.of()
                .with("event", "cas_service_ticket_accepted")
                .with("target", service.uri().getHost())
                .with("subjectId", ticket.subject().subjectId())
                .with("tenantId", ticket.subject().tenantId())
                .with("outcome", "granted")
                .text());
        return new CasValidationResult.Success(ticket.subject());
    }

    private CasValidationResult reject(CasServiceUrl service, CasErrorCode code, String description) {
        log.info("CAS service ticket rejected {}", LogFields.of()
                .with("event", "cas_service_ticket_rejected")
                .with("target", service.uri().getHost())
                .with("code", code.name())
                .with("outcome", "denied")
                .text());
        return new CasValidationResult.Failure(code, description);
    }

    private CacheKey cacheKey(String rawTicket) {
        return CacheKey.versioned(SCHEMA_VERSION, "cas", "service_ticket", crypto.digests().sha256Hex(rawTicket));
    }
}