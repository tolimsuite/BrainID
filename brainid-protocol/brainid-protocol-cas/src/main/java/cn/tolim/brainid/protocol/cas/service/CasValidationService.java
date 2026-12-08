package cn.tolim.brainid.protocol.cas.service;

import java.util.Optional;

import cn.tolim.brainid.communal.logger.fields.LogFields;
import cn.tolim.brainid.protocol.cas.domain.CasServiceUrl;
import cn.tolim.brainid.protocol.cas.domain.CasTicketId;
import cn.tolim.brainid.protocol.cas.domain.CasValidationResult;
import cn.tolim.brainid.protocol.cas.error.CasErrorCode;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

public final class CasValidationService {

    private static final Logger log = LoggerFactory.getLogger(CasValidationService.class);

    private final CasTicketService tickets;
    private final CasServiceCatalog catalog;

    public CasValidationService(CasTicketService tickets, CasServiceCatalog catalog) {
        this.tickets = tickets;
        this.catalog = catalog;
    }

    public CasValidationResult validate(String rawService, String rawTicket, boolean proxyGrantingRequested) {
        if (proxyGrantingRequested) {
            return failure(CasErrorCode.INVALID_PROXY_CALLBACK, "proxy granting tickets are not supported");
        }
        Optional<CasServiceUrl> service = CasServiceUrl.parse(rawService);
        if (service.isEmpty()) {
            return failure(
                    CasErrorCode.INVALID_REQUEST,
                    "service parameter is required and must be an absolute http(s) URL without a fragment");
        }
        if (!catalog.isRegistered(service.get())) {
            return failure(CasErrorCode.INVALID_SERVICE, "service is not registered");
        }
        if (rawTicket == null || rawTicket.isBlank()) {
            return failure(CasErrorCode.INVALID_REQUEST, "ticket parameter is required");
        }
        Optional<CasTicketId> ticketId = CasTicketId.parse(rawTicket);
        if (ticketId.isEmpty()) {
            return failure(CasErrorCode.INVALID_TICKET_SPEC, "ticket does not match the expected format");
        }
        return tickets.consume(ticketId.get(), service.get());
    }

    private static CasValidationResult failure(CasErrorCode code, String description) {
        log.info("CAS request rejected {}", LogFields.of()
                .with("event", "cas_request_rejected")
                .with("code", code.name())
                .with("outcome", "denied")
                .text());
        return new CasValidationResult.Failure(code, description);
    }
}