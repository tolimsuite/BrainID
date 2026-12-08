package cn.tolim.brainid.protocol.core.domain;

import java.time.Instant;
import java.util.Map;
import java.util.Objects;

public record ProtocolClientConfig(
        long id,
        long clientId,
        ProtocolType protocol,
        String entityId,
        String acsUrl,
        String sloUrl,
        String metadataXml,
        Map<String, String> attributes,
        Instant createdAt,
        Instant updatedAt,
        int version) {

    public ProtocolClientConfig {
        Objects.requireNonNull(protocol, "protocol must not be null");
        Objects.requireNonNull(attributes, "attributes must not be null");
        Objects.requireNonNull(createdAt, "createdAt must not be null");
        Objects.requireNonNull(updatedAt, "updatedAt must not be null");
        attributes = Map.copyOf(attributes);
    }
}