package cn.tolim.brainid.protocol.core.domain;

import java.util.Map;

import cn.tolim.brainid.communal.core.text.Texts;

public record ProtocolClientConfigDraft(
        String entityId,
        String acsUrl,
        String sloUrl,
        String metadataXml,
        Map<String, String> attributes) {

    public ProtocolClientConfigDraft {
        attributes = attributes == null ? Map.of() : Map.copyOf(attributes);
        entityId = Texts.blankToNull(entityId);
        acsUrl = Texts.blankToNull(acsUrl);
        sloUrl = Texts.blankToNull(sloUrl);
        metadataXml = Texts.blankToNull(metadataXml);
    }
}