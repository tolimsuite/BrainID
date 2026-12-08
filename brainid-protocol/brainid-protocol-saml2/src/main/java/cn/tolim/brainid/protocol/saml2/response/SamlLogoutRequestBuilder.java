package cn.tolim.brainid.protocol.saml2.response;

import java.time.Clock;
import java.util.Objects;

import cn.tolim.brainid.communal.crypto.facade.CryptoFacade;
import cn.tolim.brainid.protocol.saml2.binding.SamlXmlSerializer;
import cn.tolim.brainid.protocol.saml2.config.SamlProperties;
import cn.tolim.brainid.protocol.saml2.metadata.SamlMetadataService;
import cn.tolim.brainid.protocol.saml2.service.SamlClient;
import cn.tolim.brainid.protocol.saml2.signing.SamlSigner;
import org.opensaml.saml.common.SAMLVersion;
import org.opensaml.saml.saml2.core.LogoutRequest;
import org.opensaml.saml.saml2.core.NameID;
import org.w3c.dom.Element;

public final class SamlLogoutRequestBuilder {

    private final SamlProperties properties;
    private final CryptoFacade crypto;
    private final SamlSigner signer;
    private final Clock clock;

    public SamlLogoutRequestBuilder(
            SamlProperties properties, CryptoFacade crypto, SamlSigner signer, Clock clock) {
        this.properties = Objects.requireNonNull(properties, "properties must not be null");
        this.crypto = Objects.requireNonNull(crypto, "crypto must not be null");
        this.signer = Objects.requireNonNull(signer, "signer must not be null");
        this.clock = Objects.requireNonNull(clock, "clock must not be null");
    }

    public SamlMessage build(SamlClient client, String subjectId) {
        if (client.sloUrl() == null) {
            throw new IllegalStateException(
                    "SAML client " + client.clientId() + " has no single logout service URL");
        }
        String requestId = SamlObjects.newId(crypto);
        LogoutRequest request = SamlObjects.build(LogoutRequest.DEFAULT_ELEMENT_NAME);
        request.setID(requestId);
        request.setVersion(SAMLVersion.VERSION_20);
        request.setIssueInstant(clock.instant());
        request.setDestination(client.sloUrl());
        request.setIssuer(SamlObjects.issuer(properties.idpEntityId()));
        request.setNameID(nameId(subjectId));
        request.setNotOnOrAfter(clock.instant().plus(properties.requestTtl()));
        Element element = SamlObjects.marshall(request);
        signer.sign(element, requestId);
        return new SamlMessage(requestId, SamlXmlSerializer.serialize(element.getOwnerDocument()));
    }

    private static NameID nameId(String subjectId) {
        NameID nameId = SamlObjects.build(NameID.DEFAULT_ELEMENT_NAME);
        nameId.setFormat(SamlMetadataService.PERSISTENT_NAME_ID_FORMAT);
        nameId.setValue(subjectId);
        return nameId;
    }
}