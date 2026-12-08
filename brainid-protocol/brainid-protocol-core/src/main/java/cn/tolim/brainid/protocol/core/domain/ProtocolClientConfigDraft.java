package cn.tolim.brainid.protocol.core.domain;

import java.util.Map;
import java.util.Objects;

public record ProtocolClientConfigDraft(
        String entityId,
        String acsUrl,
        String sloUrl,
        String metadataXml,
        Map<String, String> attributes) {

    public ProtocolClientConfigDraft {
        attributes = attributes == null ? Map.of() : Map.copyOf(attributes);
        entityId = blankToNull(entityId);
        acsUrl = blankToNull(acsUrl);
        sloUrl = blankToNull(sloUrl);
        metadataXml = blankToNull(metadataXml);
    }

    private static String blankToNull(String value) {
        if (value == null) {
            return null;
        }
        String stripped = value.strip();
        return stripped.isEmpty() ? null : stripped;
    }
}