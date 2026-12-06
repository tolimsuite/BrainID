package cn.tolim.brainid.mgpt.upstream;

import cn.tolim.brainid.communal.core.constant.auth.ConstsAct;
import cn.tolim.brainid.communal.core.constant.auth.ConstsActResult;
import cn.tolim.brainid.communal.core.error.ConflictException;
import cn.tolim.brainid.communal.core.error.NotFoundException;
import cn.tolim.brainid.communal.core.error.ValidationException;
import cn.tolim.brainid.communal.crypto.cert.X509CertUtils;
import cn.tolim.brainid.communal.data.common.entity.WebContext;
import cn.tolim.brainid.communal.data.history.service.HistorySystemLogsService;
import cn.tolim.brainid.communal.data.idm.entity.UserInfo;
import cn.tolim.brainid.mgpt.support.PageResult;
import cn.tolim.brainid.mgpt.support.PageWindow;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.net.URI;
import java.time.Clock;
import java.util.List;
import java.util.Locale;

@Service
public class UpstreamSamlIdpApplicationService {

    private static final String TOPIC = "upstream_saml_idp";

    private final UpstreamSamlIdpRepository repository;
    private final HistorySystemLogsService systemLogsService;
    private final Clock clock;

    public UpstreamSamlIdpApplicationService(UpstreamSamlIdpRepository repository,
                                             HistorySystemLogsService systemLogsService,
                                             Clock clock) {
        this.repository = repository;
        this.systemLogsService = systemLogsService;
        this.clock = clock;
    }

    @Transactional(readOnly = true)
    public PageResult<UpstreamViews.UpstreamSamlIdpView> list(Integer page, Integer size,
                                                              UserInfo currentUser) {
        PageWindow window = PageWindow.of(page, size);
        long records = repository.count(currentUser.getInstId());
        List<UpstreamViews.UpstreamSamlIdpView> rows = repository
                .page(currentUser.getInstId(), window.offset(), window.size())
                .stream()
                .map(UpstreamSamlIdpApplicationService::view)
                .toList();
        int totalPages = window.totalPages(records);
        return new PageResult<>(window.page(), totalPages, totalPages, records, rows);
    }

    @Transactional(readOnly = true)
    public UpstreamViews.UpstreamSamlIdpView get(String id, UserInfo currentUser) {
        return view(requireIdp(id, currentUser));
    }

    @Transactional
    public UpstreamViews.UpstreamSamlIdpView create(
            UpstreamViews.UpstreamSamlIdpRequest request, UserInfo currentUser) {
        assertValid(request);
        String entityId = request.entityId().trim();
        requireUniqueEntityId(currentUser.getInstId(), entityId, null);
        UpstreamSamlIdp stored = repository.insert(new UpstreamSamlIdp(
                WebContext.genId(),
                currentUser.getInstId(),
                request.name().trim(),
                entityId,
                request.oauthUrl().trim(),
                trimToNull(request.sloUrl()),
                request.signingCert().trim(),
                request.nameIdFormat().trim(),
                request.attributeMapping(),
                request.jitEnabled() == 1,
                status(request.status(), UpstreamSamlIdp.ENABLED),
                currentUser.getId(),
                clock.instant()));
        audit(ConstsAct.CREATE, stored, currentUser);
        return view(stored);
    }

    @Transactional
    public UpstreamViews.UpstreamSamlIdpView update(
            String id, UpstreamViews.UpstreamSamlIdpRequest request, UserInfo currentUser) {
        UpstreamSamlIdp existing = requireIdp(id, currentUser);
        assertValid(request);
        String entityId = request.entityId().trim();
        requireUniqueEntityId(currentUser.getInstId(), entityId, existing.id());
        UpstreamSamlIdp updated = repository.update(new UpstreamSamlIdp(
                existing.id(),
                existing.instId(),
                request.name().trim(),
                entityId,
                request.oauthUrl().trim(),
                trimToNull(request.sloUrl()),
                request.signingCert().trim(),
                request.nameIdFormat().trim(),
                request.attributeMapping(),
                request.jitEnabled() == 1,
                status(request.status(), existing.status()),
                existing.createdBy(),
                existing.createdDate()));
        audit(ConstsAct.UPDATE, updated, currentUser);
        return view(updated);
    }

    @Transactional
    public void delete(String id, UserInfo currentUser) {
        UpstreamSamlIdp existing = requireIdp(id, currentUser);
        if (!repository.delete(currentUser.getInstId(), id)) {
            throw new NotFoundException("UPSTREAM_SAML_IDP_NOT_FOUND",
                    "The SAML identity provider was not found: " + id);
        }
        audit(ConstsAct.DELETE, existing, currentUser);
    }

    private UpstreamSamlIdp requireIdp(String id, UserInfo currentUser) {
        UpstreamSamlIdp idp = repository.find(currentUser.getInstId(), id);
        if (idp == null) {
            throw new NotFoundException("UPSTREAM_SAML_IDP_NOT_FOUND",
                    "The SAML identity provider was not found: " + id);
        }
        return idp;
    }

    private static void assertValid(UpstreamViews.UpstreamSamlIdpRequest request) {
        requireAbsoluteHttpUrl(request.oauthUrl());
        if (request.sloUrl() != null && !request.sloUrl().isBlank()) {
            requireAbsoluteHttpUrl(request.sloUrl());
        }
        try {
            X509CertUtils.loadCertFromPEM(request.signingCert());
        } catch (IllegalArgumentException exception) {
            throw new ValidationException("UPSTREAM_SAML_CERT_INVALID",
                    "The signing certificate is not a PEM X.509 certificate", exception);
        }
    }

    private static void requireAbsoluteHttpUrl(String value) {
        URI uri;
        try {
            uri = URI.create(value.trim());
        } catch (IllegalArgumentException exception) {
            throw new ValidationException("UPSTREAM_SAML_URL_INVALID",
                    "The endpoint URL is not a valid URL", exception);
        }
        String scheme = uri.getScheme();
        boolean http = scheme != null
                && (scheme.toLowerCase(Locale.ROOT).equals("http")
                || scheme.toLowerCase(Locale.ROOT).equals("https"));
        if (!http || uri.getHost() == null) {
            throw new ValidationException("UPSTREAM_SAML_URL_INVALID",
                    "The endpoint URL must be an absolute HTTP URL");
        }
    }

    private void requireUniqueEntityId(String instId, String entityId, String ownId) {
        UpstreamSamlIdp existing = repository.findByEntityId(instId, entityId);
        if (existing != null && !existing.id().equals(ownId)) {
            throw new ConflictException("UPSTREAM_SAML_ENTITY_ID_EXISTS",
                    "An identity provider with the entity id already exists: " + entityId);
        }
    }

    private static int status(Integer value, int fallback) {
        return value == null ? fallback : value;
    }

    private static String trimToNull(String value) {
        return value == null || value.isBlank() ? null : value.trim();
    }

    private void audit(String action, UpstreamSamlIdp idp, UserInfo currentUser) {
        systemLogsService.insert(TOPIC, "SAML identity provider " + idp.name(), action,
                ConstsActResult.SUCCESS, currentUser, idp);
    }

    private static UpstreamViews.UpstreamSamlIdpView view(UpstreamSamlIdp idp) {
        return new UpstreamViews.UpstreamSamlIdpView(
                idp.id(),
                idp.name(),
                idp.entityId(),
                idp.oauthUrl(),
                idp.sloUrl(),
                idp.signingCert(),
                idp.nameIdFormat(),
                idp.attributeMapping(),
                idp.jitEnabled() ? 1 : 0,
                idp.status(),
                idp.createdBy(),
                idp.createdDate());
    }
}