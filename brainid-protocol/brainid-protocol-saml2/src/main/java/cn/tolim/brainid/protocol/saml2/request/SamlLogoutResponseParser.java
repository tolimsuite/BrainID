package cn.tolim.brainid.protocol.saml2.request;

import java.util.Objects;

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
import org.opensaml.saml.saml2.core.LogoutResponse;
import org.w3c.dom.Document;

public final class SamlLogoutResponseParser {

    private final SamlXmlParser parser;

    public SamlLogoutResponseParser(SamlXmlParser parser) {
        this.parser = Objects.requireNonNull(parser, "parser must not be null");
    }

    public SamlLogoutResponse parse(SamlBinding binding, String samlResponse) {
        Document document;
        try {
            document = parser.parse(decode(binding, samlResponse));
        } catch (SamlXmlException e) {
            throw new SamlRequestException(
                    SamlErrorCodes.REQUEST_INVALID, SamlStatus.REQUESTER, "SAMLResponse is not well-formed XML", e);
        }
        try {
            XMLObject root = parser.unmarshal(document);
            if (!(root instanceof LogoutResponse logoutResponse)) {
                throw SamlRequestException.invalid("SAMLResponse is not a SAML 2.0 LogoutResponse");
            }
            return response(logoutResponse, document);
        } catch (SamlXmlException e) {
            throw new SamlRequestException(
                    SamlErrorCodes.REQUEST_INVALID, SamlStatus.REQUESTER, e.getMessage(), e);
        }
    }

    private static SamlLogoutResponse response(LogoutResponse logoutResponse, Document document) {
        if (!SAMLVersion.VERSION_20.equals(logoutResponse.getVersion())) {
            throw new SamlRequestException(
                    SamlErrorCodes.REQUEST_INVALID,
                    SamlStatus.VERSION_MISMATCH,
                    "LogoutResponse version must be 2.0 but was " + logoutResponse.getVersion());
        }
        if (logoutResponse.getID() == null || logoutResponse.getID().isBlank()) {
            throw SamlRequestException.invalid("LogoutResponse has no ID");
        }
        if (logoutResponse.getIssuer() == null || logoutResponse.getIssuer().getValue() == null
                || logoutResponse.getIssuer().getValue().isBlank()) {
            throw SamlRequestException.invalid("LogoutResponse has no Issuer");
        }
        return new SamlLogoutResponse(
                logoutResponse.getID(),
                logoutResponse.getIssuer().getValue().strip(),
                blankToNull(logoutResponse.getDestination()),
                blankToNull(logoutResponse.getInResponseTo()),
                statusCode(logoutResponse),
                SamlXmlNodes.firstChild(document.getDocumentElement(), XmlSignatures.NAMESPACE, "Signature").isPresent(),
                document);
    }

    private static String statusCode(LogoutResponse logoutResponse) {
        if (logoutResponse.getStatus() == null || logoutResponse.getStatus().getStatusCode() == null) {
            return null;
        }
        return blankToNull(logoutResponse.getStatus().getStatusCode().getValue());
    }

    private static String blankToNull(String value) {
        return value == null || value.isBlank() ? null : value.strip();
    }

    private static byte[] decode(SamlBinding binding, String message) {
        return switch (binding) {
            case HTTP_REDIRECT -> RedirectBinding.decode(message);
            case HTTP_POST -> PostBinding.decode(message);
        };
    }
}