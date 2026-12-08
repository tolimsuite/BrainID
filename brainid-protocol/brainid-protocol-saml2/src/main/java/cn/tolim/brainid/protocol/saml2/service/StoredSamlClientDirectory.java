package cn.tolim.brainid.protocol.saml2.service;

import java.net.URI;
import java.net.URISyntaxException;
import java.util.List;
import java.util.Objects;
import java.util.Optional;

import cn.tolim.brainid.protocol.core.domain.ProtocolClientConfig;
import cn.tolim.brainid.protocol.core.domain.ProtocolType;
import cn.tolim.brainid.protocol.core.repository.ProtocolClientConfigRepository;
import cn.tolim.brainid.protocol.saml2.error.SamlErrorCodes;
import cn.tolim.brainid.protocol.saml2.error.SamlResponderException;
import cn.tolim.brainid.protocol.saml2.metadata.SpMetadata;
import cn.tolim.brainid.protocol.saml2.metadata.SpMetadataParser;

public final class StoredSamlClientDirectory implements SamlClientDirectory {

    private final ProtocolClientConfigRepository configs;
    private final SpMetadataParser metadataParser;

    public StoredSamlClientDirectory(ProtocolClientConfigRepository configs, SpMetadataParser metadataParser) {
        this.configs = Objects.requireNonNull(configs, "configs must not be null");
        this.metadataParser = Objects.requireNonNull(metadataParser, "metadataParser must not be null");
    }

    @Override
    public Optional<SamlClient> findByEntityId(String entityId) {
        for (ProtocolClientConfig config : configs.findByProtocol(ProtocolType.SAML2)) {
            String candidate = entityId(config);
            if (entityId.equals(candidate)) {
                return Optional.of(client(config));
            }
        }
        return Optional.empty();
    }

    @Override
    public Optional<SamlClient> findByClientId(long clientId) {
        return configs.find(clientId, ProtocolType.SAML2).map(this::client);
    }

    private String entityId(ProtocolClientConfig config) {
        if (config.entityId() != null) {
            return config.entityId();
        }
        SpMetadata metadata = metadata(config);
        return metadata == null ? null : metadata.entityId();
    }

    private SamlClient client(ProtocolClientConfig config) {
        SpMetadata metadata = metadata(config);
        String entityId = config.entityId() != null ? config.entityId()
                : metadata == null ? null : metadata.entityId();
        if (entityId == null) {
            throw misconfigured(config.clientId(), "has no entity id");
        }
        String acsUrl = config.acsUrl() != null ? config.acsUrl()
                : metadata == null ? null : metadata.acsUrl();
        if (acsUrl == null) {
            throw misconfigured(config.clientId(), "has no assertion consumer service URL");
        }
        String sloUrl = config.sloUrl() != null ? config.sloUrl()
                : metadata == null ? null : metadata.sloUrl();
        return new SamlClient(
                config.clientId(),
                entityId,
                requireHttpUrl(config.clientId(), "ACS", acsUrl),
                sloUrl == null ? null : requireHttpUrl(config.clientId(), "SLO", sloUrl),
                config.attributes().get(SamlClient.VERIFY_KEY_ID_ATTRIBUTE),
                requireSignedRequest(config) || metadata != null && metadata.authnRequestsSigned(),
                metadata == null ? List.of() : metadata.signingCertificates(),
                config.attributes());
    }

    private static boolean requireSignedRequest(ProtocolClientConfig config) {
        String value = config.attributes().get(SamlClient.REQUIRE_SIGNED_REQUEST_ATTRIBUTE);
        if (value == null) {
            return false;
        }
        if ("true".equalsIgnoreCase(value.strip())) {
            return true;
        }
        if ("false".equalsIgnoreCase(value.strip())) {
            return false;
        }
        throw misconfigured(config.clientId(),
                "has an invalid " + SamlClient.REQUIRE_SIGNED_REQUEST_ATTRIBUTE + " attribute: " + value);
    }

    private SpMetadata metadata(ProtocolClientConfig config) {
        String metadataXml = config.metadataXml();
        return metadataXml == null || metadataXml.isBlank() ? null : metadataParser.parse(metadataXml);
    }

    private static String requireHttpUrl(long clientId, String name, String value) {
        URI uri;
        try {
            uri = new URI(value);
        } catch (URISyntaxException e) {
            throw new SamlResponderException(
                    SamlErrorCodes.CLIENT_MISCONFIGURED,
                    "SAML client " + clientId + " has an invalid " + name + " URL: " + value, e);
        }
        String scheme = uri.getScheme();
        boolean http = "http".equalsIgnoreCase(scheme) || "https".equalsIgnoreCase(scheme);
        if (!http || uri.getHost() == null) {
            throw misconfigured(clientId, "has a " + name + " URL that is not absolute http(s): " + value);
        }
        return value;
    }

    private static SamlResponderException misconfigured(long clientId, String detail) {
        return new SamlResponderException(
                SamlErrorCodes.CLIENT_MISCONFIGURED, "SAML client " + clientId + " " + detail);
    }
}