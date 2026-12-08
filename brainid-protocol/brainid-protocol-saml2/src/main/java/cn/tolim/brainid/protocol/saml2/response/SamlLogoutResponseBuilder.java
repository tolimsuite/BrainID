package cn.tolim.brainid.protocol.saml2.response;

import java.time.Clock;
import java.util.Objects;

import cn.tolim.brainid.communal.crypto.facade.CryptoFacade;
import cn.tolim.brainid.protocol.saml2.binding.SamlXmlSerializer;
import cn.tolim.brainid.protocol.saml2.config.SamlProperties;
import cn.tolim.brainid.protocol.saml2.service.SamlClient;
import cn.tolim.brainid.protocol.saml2.signing.SamlSigner;
import org.opensaml.saml.common.SAMLVersion;
import org.opensaml.saml.saml2.core.LogoutResponse;
import org.w3c.dom.Element;

public final class SamlLogoutResponseBuilder {

    private final SamlProperties properties;
    private final CryptoFacade crypto;
    private final SamlSigner signer;
    private final Clock clock;

    public SamlLogoutResponseBuilder(
            SamlProperties properties, CryptoFacade crypto, SamlSigner signer, Clock clock) {
        this.properties = Objects.requireNonNull(properties, "properties must not be null");
        this.crypto = Objects.requireNonNull(crypto, "crypto must not be null");
        this.signer = Objects.requireNonNull(signer, "signer must not be null");
        this.clock = Objects.requireNonNull(clock, "clock must not be null");
    }

    public String build(SamlClient client, String inResponseTo) {
        LogoutResponse response = SamlObjects.build(LogoutResponse.DEFAULT_ELEMENT_NAME);
        response.setID(SamlObjects.newId(crypto));
        response.setVersion(SAMLVersion.VERSION_20);
        response.setIssueInstant(clock.instant());
        response.setDestination(client.sloUrl());
        response.setInResponseTo(inResponseTo);
        response.setIssuer(SamlObjects.issuer(properties.idpEntityId()));
        response.setStatus(SamlObjects.successStatus());
        Element element = SamlObjects.marshall(response);
        signer.sign(element, response.getID());
        return SamlXmlSerializer.serialize(element.getOwnerDocument());
    }
}