package cn.tolim.brainid.protocol.saml2;

import java.time.Instant;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;

import cn.tolim.brainid.protocol.core.domain.ProtocolClientConfig;
import cn.tolim.brainid.protocol.core.domain.ProtocolClientConfigDraft;
import cn.tolim.brainid.protocol.core.domain.ProtocolType;
import cn.tolim.brainid.protocol.core.repository.ProtocolClientConfigRepository;

public final class InMemoryProtocolClientConfigRepository implements ProtocolClientConfigRepository {

    private final Map<Long, ProtocolClientConfig> configs = new LinkedHashMap<>();

    public void register(ProtocolClientConfig config) {
        configs.put(config.clientId(), config);
    }

    @Override
    public Optional<ProtocolClientConfig> find(long clientId, ProtocolType protocol) {
        return Optional.ofNullable(configs.get(clientId))
                .filter(config -> config.protocol() == protocol);
    }

    @Override
    public List<ProtocolClientConfig> findByProtocol(ProtocolType protocol) {
        return configs.values().stream()
                .filter(config -> config.protocol() == protocol)
                .toList();
    }

    @Override
    public ProtocolClientConfig create(long clientId, ProtocolType protocol, ProtocolClientConfigDraft draft) {
        throw new UnsupportedOperationException("create is not supported by the in-memory repository");
    }

    @Override
    public ProtocolClientConfig update(ProtocolClientConfig config, ProtocolClientConfigDraft draft) {
        throw new UnsupportedOperationException("update is not supported by the in-memory repository");
    }

    public static ProtocolClientConfig config(
            long clientId,
            String entityId,
            String acsUrl,
            String sloUrl,
            String metadataXml,
            Map<String, String> attributes) {
        Instant now = Instant.parse("2026-01-01T00:00:00Z");
        return new ProtocolClientConfig(
                clientId, clientId, ProtocolType.SAML2, entityId, acsUrl, sloUrl, metadataXml, attributes, now, now, 0);
    }
}