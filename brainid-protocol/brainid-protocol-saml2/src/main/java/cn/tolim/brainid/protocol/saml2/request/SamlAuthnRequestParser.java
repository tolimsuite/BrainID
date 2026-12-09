package cn.tolim.brainid.protocol.saml2.request;

import java.util.Objects;

import cn.tolim.brainid.communal.core.text.Texts;
import cn.tolim.brainid.protocol.saml2.binding.PostBinding;
import cn.tolim.brainid.protocol.saml2.binding.RedirectBinding;
import cn.tolim.brainid.protocol.saml2.binding.SamlBinding;
import cn.tolim.brainid.protocol.saml2.binding.SamlXmlException;
import cn.tolim.brainid.protocol.saml2.binding.SamlXmlNodes;
import cn.tolim.brainid.protocol.saml2.binding.SamlXmlParser;
import cn.tolim.brainid.protocol.saml2.error.SamlErrorCodes;
import cn.tolim.brainid.protocol.saml2.error.SamlRequestException;
import cn.tolim.brainid.protocol.saml2.error.SamlStatus;
import cn.tolim.brainid.protocol.saml2.signing.XmlSignatures;
import org.opensaml.core.xml.XMLObject;
import org.opensaml.saml.common.SAMLVersion;
import org.opensaml.saml.saml2.core.AuthnRequest;
import org.opensaml.saml.saml2.core.NameIDPolicy;
import org.w3c.dom.Document;

public final class SamlAuthnRequestParser {

    private final SamlXmlParser parser;

    public SamlAuthnRequestParser(SamlXmlParser parser) {
        this.parser = Objects.requireNonNull(parser, "parser must not be null");
    }

    public SamlAuthnRequest parse(SamlBinding binding, String samlRequest) {
        Document document;
        try {
            document = parser.parse(decode(binding, samlRequest));
        } catch (SamlXmlException e) {
            throw new SamlRequestException(
                    SamlErrorCodes.REQUEST_INVALID, SamlStatus.REQUESTER, "SAMLRequest is not well-formed XML", e);
        }
        try {
            XMLObject root = parser.unmarshal(document);
            if (!(root instanceof AuthnRequest authnRequest)) {
                throw SamlRequestException.invalid("SAMLRequest is not a SAML 2.0 AuthnRequest");
            }
            return request(authnRequest, document);
        } catch (SamlXmlException e) {
            throw new SamlRequestException(
                    SamlErrorCodes.REQUEST_INVALID, SamlStatus.REQUESTER, e.getMessage(), e);
        }
    }

    private static SamlAuthnRequest request(AuthnRequest authnRequest, Document document) {
        if (!SAMLVersion.VERSION_20.equals(authnRequest.getVersion())) {
            throw new SamlRequestException(
                    SamlErrorCodes.REQUEST_INVALID,
                    SamlStatus.VERSION_MISMATCH,
                    "AuthnRequest version must be 2.0 but was " + authnRequest.getVersion());
        }
        if (authnRequest.getID() == null || authnRequest.getID().isBlank()) {
            throw SamlRequestException.invalid("AuthnRequest has no ID");
        }
        if (authnRequest.getIssueInstant() == null) {
            throw SamlRequestException.invalid("AuthnRequest has no IssueInstant");
        }
        if (authnRequest.getIssuer() == null || authnRequest.getIssuer().getValue() == null
                || authnRequest.getIssuer().getValue().isBlank()) {
            throw SamlRequestException.invalid("AuthnRequest has no Issuer");
        }
        NameIDPolicy nameIdPolicy = authnRequest.getNameIDPolicy();
        return new SamlAuthnRequest(
                authnRequest.getID(),
                authnRequest.getIssuer().getValue().strip(),
                Texts.blankToNull(authnRequest.getDestination()),
                Texts.blankToNull(authnRequest.getAssertionConsumerServiceURL()),
                Texts.blankToNull(authnRequest.getProtocolBinding()),
                nameIdPolicy == null ? null : Texts.blankToNull(nameIdPolicy.getFormat()),
                authnRequest.getIssueInstant(),
                Boolean.TRUE.equals(authnRequest.isPassive()),
                Boolean.TRUE.equals(authnRequest.isForceAuthn()),
                SamlXmlNodes.firstChild(document.getDocumentElement(), XmlSignatures.NAMESPACE, "Signature").isPresent(),
                document);
    }

    private static byte[] decode(SamlBinding binding, String samlRequest) {
        return switch (binding) {
            case HTTP_REDIRECT -> RedirectBinding.decode(samlRequest);
            case HTTP_POST -> PostBinding.decode(samlRequest);
        };
    }
}