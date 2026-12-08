package cn.tolim.brainid.protocol.core.service;

import java.net.URI;
import java.net.URISyntaxException;
import java.util.Map;
import java.util.Objects;

import cn.tolim.brainid.communal.core.error.NotFoundException;
import cn.tolim.brainid.communal.core.error.ValidationException;
import cn.tolim.brainid.protocol.core.domain.ProtocolClientConfig;
import cn.tolim.brainid.protocol.core.domain.ProtocolClientConfigDraft;
import cn.tolim.brainid.protocol.core.domain.ProtocolType;
import cn.tolim.brainid.protocol.core.error.ProtocolErrorCodes;
import cn.tolim.brainid.protocol.core.repository.ProtocolClientConfigRepository;

public final class ProtocolClientConfigService {

    private final ProtocolClientConfigRepository repository;

    public ProtocolClientConfigService(ProtocolClientConfigRepository repository) {
        this.repository = repository;
    }

    public ProtocolClientConfig configure(long clientId, ProtocolType protocol, ProtocolClientConfigDraft draft) {
        if (clientId <= 0) {
            throw new IllegalArgumentException("clientId must be positive but was " + clientId);
        }
        Objects.requireNonNull(protocol, "protocol must not be null");
        Objects.requireNonNull(draft, "draft must not be null");
        validate(protocol, draft);
        return repository.find(clientId, protocol)
                .map(existing -> repository.update(existing, draft))
                .orElseGet(() -> repository.create(clientId, protocol, draft));
    }

    public ProtocolClientConfig require(long clientId, ProtocolType protocol) {
        return repository.find(clientId, protocol)
                .orElseThrow(() -> new NotFoundException(
                        ProtocolErrorCodes.CLIENT_CONFIG_NOT_FOUND,
                        "protocol config not found for client " + clientId + " and " + protocol.databaseValue()));
    }

    private static void validate(ProtocolType protocol, ProtocolClientConfigDraft draft) {
        if (protocol == ProtocolType.SAML2) {
            requireUri(draft.entityId(), "entityId");
            requireHttpUrl(draft.acsUrl(), "acsUrl");
            if (draft.sloUrl() != null) {
                requireHttpUrl(draft.sloUrl(), "sloUrl");
            }
        }
        for (Map.Entry<String, String> attribute : draft.attributes().entrySet()) {
            if (attribute.getKey() == null || attribute.getKey().isBlank()) {
                throw new ValidationException(
                        ProtocolErrorCodes.INVALID_CLIENT_CONFIG, "protocol attribute name must not be blank");
            }
            if (attribute.getValue() == null) {
                throw new ValidationException(
                        ProtocolErrorCodes.INVALID_CLIENT_CONFIG,
                        "protocol attribute value must not be null: " + attribute.getKey());
            }
        }
    }

    private static void requireUri(String value, String field) {
        if (value == null) {
            throw new ValidationException(
                    ProtocolErrorCodes.INVALID_CLIENT_CONFIG, field + " is required for SAML2");
        }
        try {
            new URI(value);
        } catch (URISyntaxException e) {
            throw new ValidationException(
                    ProtocolErrorCodes.INVALID_CLIENT_CONFIG, field + " is not a valid URI: " + value);
        }
    }

    private static void requireHttpUrl(String value, String field) {
        if (value == null) {
            throw new ValidationException(
                    ProtocolErrorCodes.INVALID_CLIENT_CONFIG, field + " is required for SAML2");
        }
        URI uri;
        try {
            uri = new URI(value);
        } catch (URISyntaxException e) {
            throw new ValidationException(
                    ProtocolErrorCodes.INVALID_CLIENT_CONFIG, field + " is not a valid URI: " + value);
        }
        String scheme = uri.getScheme();
        boolean http = "http".equalsIgnoreCase(scheme) || "https".equalsIgnoreCase(scheme);
        if (!http || uri.getHost() == null || uri.getRawFragment() != null) {
            throw new ValidationException(
                    ProtocolErrorCodes.INVALID_CLIENT_CONFIG,
                    field + " must be an absolute http(s) URL without a fragment: " + value);
        }
    }
}