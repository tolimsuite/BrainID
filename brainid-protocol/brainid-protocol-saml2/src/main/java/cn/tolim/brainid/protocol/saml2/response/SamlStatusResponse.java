package cn.tolim.brainid.protocol.saml2.response;

import java.time.Clock;
import java.util.Objects;

import cn.tolim.brainid.communal.crypto.facade.CryptoFacade;
import cn.tolim.brainid.protocol.saml2.binding.SamlXmlSerializer;
import cn.tolim.brainid.protocol.saml2.config.SamlProperties;
import org.opensaml.saml.common.SAMLVersion;
import org.opensaml.saml.saml2.core.Response;
import org.opensaml.saml.saml2.core.Status;
import org.opensaml.saml.saml2.core.StatusCode;
import org.opensaml.saml.saml2.core.StatusMessage;
import org.w3c.dom.Element;

public final class SamlStatusResponse {

    private final SamlProperties properties;
    private final CryptoFacade crypto;
    private final Clock clock;

    public SamlStatusResponse(SamlProperties properties, CryptoFacade crypto, Clock clock) {
        this.properties = Objects.requireNonNull(properties, "properties must not be null");
        this.crypto = Objects.requireNonNull(crypto, "crypto must not be null");
        this.clock = Objects.requireNonNull(clock, "clock must not be null");
    }

    public String render(String statusCode, String message) {
        Response response = SamlObjects.build(Response.DEFAULT_ELEMENT_NAME);
        response.setID(SamlObjects.newId(crypto));
        response.setVersion(SAMLVersion.VERSION_20);
        response.setIssueInstant(clock.instant());
        response.setIssuer(SamlObjects.issuer(properties.idpEntityId()));
        response.setStatus(status(statusCode, message));
        Element element = SamlObjects.marshall(response);
        return SamlXmlSerializer.serialize(element.getOwnerDocument());
    }

    private static Status status(String statusCode, String message) {
        StatusCode code = SamlObjects.build(StatusCode.DEFAULT_ELEMENT_NAME);
        code.setValue(statusCode);
        Status status = SamlObjects.build(Status.DEFAULT_ELEMENT_NAME);
        status.setStatusCode(code);
        StatusMessage statusMessage = SamlObjects.build(StatusMessage.DEFAULT_ELEMENT_NAME);
        statusMessage.setValue(message);
        status.setStatusMessage(statusMessage);
        return status;
    }
}