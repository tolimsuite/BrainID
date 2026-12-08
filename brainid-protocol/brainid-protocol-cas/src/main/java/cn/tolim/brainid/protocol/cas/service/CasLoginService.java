package cn.tolim.brainid.protocol.cas.service;

import java.net.URI;
import java.net.URLEncoder;
import java.nio.charset.StandardCharsets;

import cn.tolim.brainid.communal.core.error.ValidationException;
import cn.tolim.brainid.protocol.cas.domain.CasServiceUrl;
import cn.tolim.brainid.protocol.core.domain.ProtocolSubject;
import cn.tolim.brainid.protocol.core.error.ProtocolErrorCodes;

public final class CasLoginService {

    private final CasSubjectResolver subjectResolver;
    private final CasTicketService tickets;
    private final CasServiceCatalog catalog;
    private final URI loginPage;

    public CasLoginService(
            CasSubjectResolver subjectResolver, CasTicketService tickets, CasServiceCatalog catalog, URI loginPage) {
        this.subjectResolver = subjectResolver;
        this.tickets = tickets;
        this.catalog = catalog;
        this.loginPage = loginPage;
    }

    public URI login(String rawService) {
        CasServiceUrl service = requireRegisteredService(rawService);
        return subjectResolver.currentSubject()
                .map(subject -> redirectWithTicket(service, subject))
                .orElseGet(() -> redirectToLoginPage(service));
    }

    private URI redirectWithTicket(CasServiceUrl service, ProtocolSubject subject) {
        return URI.create(service.withTicket(tickets.issue(service, subject)));
    }

    private URI redirectToLoginPage(CasServiceUrl service) {
        String encodedService = URLEncoder.encode(service.uri().toString(), StandardCharsets.UTF_8);
        String rawQuery = loginPage.getRawQuery();
        String separator;
        if (rawQuery == null) {
            separator = "?";
        } else if (rawQuery.isEmpty()) {
            separator = "";
        } else {
            separator = "&";
        }
        return URI.create(loginPage + separator + "service=" + encodedService);
    }

    private CasServiceUrl requireRegisteredService(String rawService) {
        CasServiceUrl service = CasServiceUrl.parse(rawService)
                .orElseThrow(() -> new ValidationException(
                        ProtocolErrorCodes.REQUEST_INVALID,
                        "service parameter is required and must be an absolute http(s) URL without a fragment"));
        if (!catalog.isRegistered(service)) {
            throw new ValidationException(ProtocolErrorCodes.REQUEST_INVALID, "service is not registered");
        }
        return service;
    }
}