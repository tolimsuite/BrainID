package cn.tolim.brainid.mgpt.upstream;

import cn.tolim.brainid.communal.core.constant.auth.ConstsStatus;
import cn.tolim.brainid.communal.core.error.NotFoundException;
import cn.tolim.brainid.communal.core.error.ValidationException;
import cn.tolim.brainid.communal.crypto.password.PasswordReciprocal;
import cn.tolim.brainid.communal.data.idm.entity.UserInfo;
import cn.tolim.brainid.mgpt.support.PageWindow;
import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.apache.commons.lang3.StringUtils;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Clock;
import java.time.Instant;
import java.util.List;
import java.util.Map;
import java.util.Set;

@Service
public class UpstreamOidcIdpApplicationService {

    private static final ObjectMapper MAPPER = new ObjectMapper();
    private static final String DEFAULT_SCOPES = "openid profile email";
    private static final Set<String> ATTRIBUTE_FIELDS =
            Set.of("username", "email", "displayName", "givenName", "familyName");

    private final UpstreamOidcIdpRepository repository;
    private final OidcDiscoveryClient discoveryClient;
    private final PasswordReciprocal secretCipher;
    private final Clock clock;

    public UpstreamOidcIdpApplicationService(UpstreamOidcIdpRepository repository,
                                             OidcDiscoveryClient discoveryClient,
                                             PasswordReciprocal secretCipher,
                                             Clock clock) {
        this.repository = repository;
        this.discoveryClient = discoveryClient;
        this.secretCipher = secretCipher;
        this.clock = clock;
    }

    public UpstreamOidcViews.IdpPage page(Integer page, Integer size, UserInfo currentUser) {
        PageWindow window = PageWindow.of(page, size);
        long total = repository.count(currentUser.getInstId());
        List<UpstreamOidcViews.IdpView> rows =
                repository.page(currentUser.getInstId(), window.offset(), window.size())
                        .stream()
                        .map(UpstreamOidcIdpApplicationService::view)
                        .toList();
        return new UpstreamOidcViews.IdpPage(window.page(), window.size(), total, rows);
    }

    public UpstreamOidcViews.IdpView get(String id, UserInfo currentUser) {
        return view(require(id, currentUser));
    }

    @Transactional
    public UpstreamOidcViews.IdpView create(UpstreamOidcViews.IdpRequest request,
                                            UserInfo currentUser) {
        if (StringUtils.isBlank(request.clientSecret())) {
            throw new ValidationException("OIDC_CLIENT_SECRET_REQUIRED",
                    "A client secret is required to create an upstream OIDC identity provider");
        }
        UpstreamOidcEndpoints endpoints = resolveEndpoints(request);
        UpstreamOidcIdp stored = repository.insert(new UpstreamOidcIdp(
                null,
                currentUser.getInstId(),
                request.name().trim(),
                normalizeIssuer(request.issuer()),
                request.clientId().trim(),
                secretCipher.encode(request.clientSecret()),
                scopes(request.scopes()),
                endpoints.authorizationEndpoint(),
                endpoints.tokenEndpoint(),
                endpoints.userinfoEndpoint(),
                endpoints.jwksUri(),
                attributeMapping(request.attributeMapping()),
                Boolean.TRUE.equals(request.jitEnabled()),
                status(request.status()),
                currentUser.getUsername(),
                clock.instant()));
        return view(stored);
    }

    @Transactional
    public UpstreamOidcViews.IdpView update(String id, UpstreamOidcViews.IdpRequest request,
                                            UserInfo currentUser) {
        UpstreamOidcIdp existing = require(id, currentUser);
        String secret = StringUtils.isBlank(request.clientSecret())
                ? existing.clientSecretCiphertext()
                : secretCipher.encode(request.clientSecret());
        UpstreamOidcEndpoints endpoints = resolveEndpoints(request);
        UpstreamOidcIdp stored = repository.update(new UpstreamOidcIdp(
                existing.id(),
                existing.instId(),
                request.name().trim(),
                normalizeIssuer(request.issuer()),
                request.clientId().trim(),
                secret,
                scopes(request.scopes()),
                endpoints.authorizationEndpoint(),
                endpoints.tokenEndpoint(),
                endpoints.userinfoEndpoint(),
                endpoints.jwksUri(),
                attributeMapping(request.attributeMapping()),
                Boolean.TRUE.equals(request.jitEnabled()),
                status(request.status()),
                existing.createdBy(),
                existing.createdDate()));
        return view(stored);
    }

    @Transactional
    public void delete(String id, UserInfo currentUser) {
        if (!repository.delete(currentUser.getInstId(), id)) {
            throw notFound(id);
        }
    }

    public UpstreamOidcViews.DiscoveryResult discover(UpstreamOidcViews.DiscoveryRequest request) {
        OidcDiscoveryClient.OidcDiscoveryDocument document =
                discoveryClient.discover(request.issuer().trim());
        return new UpstreamOidcViews.DiscoveryResult(
                document.authorizationEndpoint(),
                document.tokenEndpoint(),
                document.userinfoEndpoint(),
                document.jwksUri());
    }

    private UpstreamOidcIdp require(String id, UserInfo currentUser) {
        UpstreamOidcIdp idp = repository.find(currentUser.getInstId(), id);
        if (idp == null) {
            throw notFound(id);
        }
        return idp;
    }

    private UpstreamOidcEndpoints resolveEndpoints(UpstreamOidcViews.IdpRequest request) {
        String authorizationEndpoint = StringUtils.trimToNull(request.authorizationEndpoint());
        String tokenEndpoint = StringUtils.trimToNull(request.tokenEndpoint());
        String userinfoEndpoint = StringUtils.trimToNull(request.userinfoEndpoint());
        String jwksUri = StringUtils.trimToNull(request.jwksUri());
        if (authorizationEndpoint != null && tokenEndpoint != null && jwksUri != null) {
            return new UpstreamOidcEndpoints(authorizationEndpoint, tokenEndpoint,
                    userinfoEndpoint, jwksUri);
        }
        OidcDiscoveryClient.OidcDiscoveryDocument document =
                discoveryClient.discover(normalizeIssuer(request.issuer()));
        return new UpstreamOidcEndpoints(
                authorizationEndpoint != null
                        ? authorizationEndpoint : document.authorizationEndpoint(),
                tokenEndpoint != null ? tokenEndpoint : document.tokenEndpoint(),
                userinfoEndpoint != null ? userinfoEndpoint : document.userinfoEndpoint(),
                jwksUri != null ? jwksUri : document.jwksUri());
    }

    private static String normalizeIssuer(String issuer) {
        String trimmed = issuer.trim();
        // The id_token issuer comparison is exact, so a stored trailing slash must not survive.
        return trimmed.endsWith("/") ? trimmed.substring(0, trimmed.length() - 1) : trimmed;
    }

    private static String scopes(String scopes) {
        return StringUtils.isBlank(scopes) ? DEFAULT_SCOPES : scopes.trim();
    }

    private static int status(Integer status) {
        return status == null ? ConstsStatus.ACTIVE : status;
    }

    private static String attributeMapping(String mapping) {
        String trimmed = StringUtils.trimToNull(mapping);
        if (trimmed == null) {
            return null;
        }
        try {
            JsonNode node = MAPPER.readTree(trimmed);
            if (node == null || !node.isObject()) {
                throw invalidMapping();
            }
            for (Map.Entry<String, JsonNode> field : node.properties()) {
                if (!ATTRIBUTE_FIELDS.contains(field.getKey())
                        || !field.getValue().isTextual()
                        || field.getValue().asText().isBlank()) {
                    throw invalidMapping();
                }
            }
        } catch (JsonProcessingException exception) {
            throw new ValidationException("OIDC_ATTRIBUTE_MAPPING_INVALID",
                    "Attribute mapping must be a JSON object that maps local fields to claim names",
                    exception);
        }
        return trimmed;
    }

    private static ValidationException invalidMapping() {
        return new ValidationException("OIDC_ATTRIBUTE_MAPPING_INVALID",
                "Attribute mapping keys must be username, email, displayName, givenName or"
                        + " familyName and every value must name a claim");
    }

    private static NotFoundException notFound(String id) {
        return new NotFoundException("OIDC_IDP_NOT_FOUND",
                "Upstream OIDC identity provider was not found: " + id);
    }

    private static UpstreamOidcViews.IdpView view(UpstreamOidcIdp idp) {
        return new UpstreamOidcViews.IdpView(
                idp.id(),
                idp.name(),
                idp.issuer(),
                idp.clientId(),
                idp.scopes(),
                idp.authorizationEndpoint(),
                idp.tokenEndpoint(),
                idp.userinfoEndpoint(),
                idp.jwksUri(),
                idp.attributeMapping(),
                idp.jitEnabled(),
                idp.status(),
                idp.createdBy(),
                idp.createdDate());
    }

    private record UpstreamOidcEndpoints(
            String authorizationEndpoint,
            String tokenEndpoint,
            String userinfoEndpoint,
            String jwksUri) {
    }
}