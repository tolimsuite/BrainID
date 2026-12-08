package cn.tolim.brainid.protocol.cas.service;

import java.net.URI;
import java.util.Optional;

import cn.tolim.brainid.communal.core.error.ValidationException;
import cn.tolim.brainid.communal.logger.fields.LogFields;
import cn.tolim.brainid.protocol.cas.domain.CasServiceUrl;
import cn.tolim.brainid.protocol.core.error.ProtocolErrorCodes;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

public final class CasLogoutService {

    private static final Logger log = LoggerFactory.getLogger(CasLogoutService.class);

    private final CasSessionRevoker revoker;
    private final CasServiceCatalog catalog;
    private final URI defaultService;

    public CasLogoutService(CasSessionRevoker revoker, CasServiceCatalog catalog, URI defaultService) {
        this.revoker = revoker;
        this.catalog = catalog;
        this.defaultService = defaultService;
    }

    public Optional<URI> logout(String rawService) {
        // The session is revoked before the redirect target is checked so a rejected target cannot keep it alive.
        Optional<String> revokedLoginId = revoker.revokeCurrent();
        log.info("CAS logout completed {}", LogFields.of()
                .with("event", "cas_logout")
                .with("subjectId", revokedLoginId.orElse("anonymous"))
                .with("outcome", "logged_out")
                .text());
        if (rawService == null || rawService.isBlank()) {
            return Optional.ofNullable(defaultService);
        }
        CasServiceUrl service = CasServiceUrl.parse(rawService)
                .orElseThrow(() -> new ValidationException(
                        ProtocolErrorCodes.REQUEST_INVALID,
                        "service parameter must be an absolute http(s) URL without a fragment"));
        if (!catalog.isRegistered(service)) {
            throw new ValidationException(ProtocolErrorCodes.REQUEST_INVALID, "service is not registered");
        }
        return Optional.of(service.uri());
    }
}