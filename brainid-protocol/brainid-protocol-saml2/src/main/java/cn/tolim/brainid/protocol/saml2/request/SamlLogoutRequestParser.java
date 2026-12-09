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
import org.opensaml.saml.saml2.core.LogoutRequest;
import org.w3c.dom.Document;

public final class SamlLogoutRequestParser {

    private final SamlXmlParser parser;

    public SamlLogoutRequestParser(SamlXmlParser parser) {
        this.parser = Objects.requireNonNull(parser, "parser must not be null");
    }

    public SamlLogoutRequest parse(SamlBinding binding, String samlRequest) {
        Document document;
        try {
            document = parser.parse(decode(binding, samlRequest));
        } catch (SamlXmlException e) {
            throw new SamlRequestException(
                    SamlErrorCodes.REQUEST_INVALID, SamlStatus.REQUESTER, "SAMLRequest is not well-formed XML", e);
        }
        try {
            XMLObject root = parser.unmarshal(document);
            if (!(root instanceof LogoutRequest logoutRequest)) {
                throw SamlRequestException.invalid("SAMLRequest is not a SAML 2.0 LogoutRequest");
            }
            return request(logoutRequest, document);
        } catch (SamlXmlException e) {
            throw new SamlRequestException(
                    SamlErrorCodes.REQUEST_INVALID, SamlStatus.REQUESTER, e.getMessage(), e);
        }
    }

    public void requireWellFormed(SamlBinding binding, String samlResponse) {
        try {
            parser.parse(decode(binding, samlResponse));
        } catch (SamlXmlException e) {
            throw new SamlRequestException(
                    SamlErrorCodes.REQUEST_INVALID, SamlStatus.REQUESTER, "SAMLResponse is not well-formed XML", e);
        }
    }

    private static SamlLogoutRequest request(LogoutRequest logoutRequest, Document document) {
        if (!SAMLVersion.VERSION_20.equals(logoutRequest.getVersion())) {
            throw new SamlRequestException(
                    SamlErrorCodes.REQUEST_INVALID,
                    SamlStatus.VERSION_MISMATCH,
                    "LogoutRequest version must be 2.0 but was " + logoutRequest.getVersion());
        }
        if (logoutRequest.getID() == null || logoutRequest.getID().isBlank()) {
            throw SamlRequestException.invalid("LogoutRequest has no ID");
        }
        if (logoutRequest.getIssuer() == null || logoutRequest.getIssuer().getValue() == null
                || logoutRequest.getIssuer().getValue().isBlank()) {
            throw SamlRequestException.invalid("LogoutRequest has no Issuer");
        }
        String destination = logoutRequest.getDestination();
        return new SamlLogoutRequest(
                logoutRequest.getID(),
                logoutRequest.getIssuer().getValue().strip(),
                Texts.blankToNull(destination),
                logoutRequest.getIssueInstant(),
                logoutRequest.getNotOnOrAfter(),
                SamlXmlNodes.firstChild(document.getDocumentElement(), XmlSignatures.NAMESPACE, "Signature").isPresent(),
                document);
    }

    private static byte[] decode(SamlBinding binding, String message) {
        return switch (binding) {
            case HTTP_REDIRECT -> RedirectBinding.decode(message);
            case HTTP_POST -> PostBinding.decode(message);
        };
    }
}