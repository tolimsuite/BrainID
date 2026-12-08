package cn.tolim.brainid.protocol.saml2;

import java.net.URLEncoder;
import java.nio.charset.StandardCharsets;
import java.time.Instant;
import java.util.Base64;

import javax.xml.namespace.QName;

import cn.tolim.brainid.communal.crypto.facade.CryptoFacade;
import cn.tolim.brainid.protocol.saml2.binding.PostBinding;
import cn.tolim.brainid.protocol.saml2.binding.RedirectBinding;
import cn.tolim.brainid.protocol.saml2.binding.SamlXmlParser;
import cn.tolim.brainid.protocol.saml2.binding.SamlXmlSerializer;
import cn.tolim.brainid.protocol.saml2.config.SamlOpenSaml;
import cn.tolim.brainid.protocol.saml2.signing.SamlSigner;
import cn.tolim.brainid.protocol.saml2.signing.XmlSignatures;
import org.opensaml.core.xml.XMLObject;
import org.opensaml.core.xml.config.XMLObjectProviderRegistrySupport;
import org.opensaml.core.xml.io.MarshallingException;
import org.opensaml.core.xml.util.XMLObjectSupport;
import org.opensaml.saml.common.SAMLVersion;
import org.opensaml.saml.saml2.core.AuthnRequest;
import org.opensaml.saml.saml2.core.Issuer;
import org.opensaml.saml.saml2.core.LogoutRequest;
import org.opensaml.saml.saml2.core.LogoutResponse;
import org.opensaml.saml.saml2.core.Status;
import org.opensaml.saml.saml2.core.StatusCode;
import org.w3c.dom.Document;
import org.w3c.dom.Element;

public final class SamlTestRequests {

    public static AuthnRequest authnRequest(String id, String issuer, Instant issueInstant) {
        AuthnRequest request = build(AuthnRequest.DEFAULT_ELEMENT_NAME);
        request.setID(id);
        request.setVersion(SAMLVersion.VERSION_20);
        request.setIssueInstant(issueInstant);
        request.setIssuer(issuer(issuer));
        return request;
    }

    public static LogoutRequest logoutRequest(String id, String issuer, Instant issueInstant) {
        LogoutRequest request = build(LogoutRequest.DEFAULT_ELEMENT_NAME);
        request.setID(id);
        request.setVersion(SAMLVersion.VERSION_20);
        request.setIssueInstant(issueInstant);
        request.setIssuer(issuer(issuer));
        return request;
    }

    public static LogoutResponse logoutResponse(String id, String issuer, String inResponseTo) {
        LogoutResponse response = build(LogoutResponse.DEFAULT_ELEMENT_NAME);
        response.setID(id);
        response.setVersion(SAMLVersion.VERSION_20);
        response.setIssueInstant(Instant.parse("2026-01-01T00:00:00Z"));
        response.setIssuer(issuer(issuer));
        response.setInResponseTo(inResponseTo);
        StatusCode code = build(StatusCode.DEFAULT_ELEMENT_NAME);
        code.setValue(StatusCode.SUCCESS);
        Status status = build(Status.DEFAULT_ELEMENT_NAME);
        status.setStatusCode(code);
        response.setStatus(status);
        return response;
    }

    public static Document document(XMLObject message) {
        try {
            Element element = XMLObjectProviderRegistrySupport.getMarshallerFactory()
                    .getMarshaller(message)
                    .marshall(message);
            String xml = SamlXmlSerializer.serialize(element.getOwnerDocument());
            return new SamlXmlParser().parse(xml.getBytes(StandardCharsets.UTF_8));
        } catch (MarshallingException e) {
            throw new IllegalStateException("cannot marshal a test SAML message", e);
        }
    }

    public static String xml(Document document) {
        return SamlXmlSerializer.serialize(document);
    }

    public static String post(Document document) {
        return PostBinding.encode(xml(document).getBytes(StandardCharsets.UTF_8));
    }

    public static String redirect(Document document) {
        return RedirectBinding.encode(xml(document).getBytes(StandardCharsets.UTF_8));
    }

    public static Document sign(Document document, CryptoFacade crypto, String keyId) {
        Element root = document.getDocumentElement();
        new SamlSigner(crypto, keyId).sign(root, root.getAttribute("ID"));
        return document;
    }

    public record SignedRedirect(
            String samlRequest, String relayState, String signature, String sigAlg, String rawQuery) {
    }

    public static SignedRedirect signedRedirect(
            String samlRequest, String relayState, CryptoFacade crypto, String keyId) {
        StringBuilder query = new StringBuilder("SAMLRequest=").append(encode(samlRequest));
        if (relayState != null) {
            query.append("&RelayState=").append(encode(relayState));
        }
        query.append("&SigAlg=").append(encode(XmlSignatures.RSA_SHA256));
        String signature = Base64.getEncoder()
                .encodeToString(crypto.signatures().sign(keyId, query.toString().getBytes(StandardCharsets.UTF_8)));
        String rawQuery = query + "&Signature=" + encode(signature);
        return new SignedRedirect(samlRequest, relayState, signature, XmlSignatures.RSA_SHA256, rawQuery);
    }

    private static String encode(String value) {
        return URLEncoder.encode(value, StandardCharsets.UTF_8);
    }

    public static <T extends XMLObject> T newObject(QName elementName) {
        return build(elementName);
    }

    private static Issuer issuer(String value) {
        Issuer issuer = build(Issuer.DEFAULT_ELEMENT_NAME);
        issuer.setValue(value);
        return issuer;
    }

    private static <T extends XMLObject> T build(QName elementName) {
        SamlOpenSaml.initialize();
        @SuppressWarnings("unchecked")
        T object = (T) XMLObjectSupport.buildXMLObject(elementName);
        return object;
    }

    private SamlTestRequests() {
    }
}