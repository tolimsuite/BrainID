package cn.tolim.brainid.protocol.saml2.metadata;

import java.net.URI;
import java.net.URISyntaxException;
import java.nio.charset.StandardCharsets;
import java.util.List;
import java.util.Objects;

import cn.tolim.brainid.protocol.saml2.binding.SamlBinding;
import cn.tolim.brainid.protocol.saml2.binding.SamlXmlException;
import cn.tolim.brainid.protocol.saml2.binding.SamlXmlParser;
import cn.tolim.brainid.protocol.saml2.error.SamlErrorCodes;
import cn.tolim.brainid.protocol.saml2.error.SamlResponderException;
import org.opensaml.core.xml.XMLObject;
import org.opensaml.saml.common.xml.SAMLConstants;
import org.opensaml.saml.saml2.metadata.Endpoint;
import org.opensaml.saml.saml2.metadata.EntityDescriptor;
import org.opensaml.saml.saml2.metadata.KeyDescriptor;
import org.opensaml.saml.saml2.metadata.SPSSODescriptor;
import org.opensaml.saml.saml2.metadata.SingleLogoutService;
import org.opensaml.security.credential.UsageType;
import org.opensaml.xmlsec.signature.X509Certificate;
import org.w3c.dom.Document;

public final class SpMetadataParser {

    private final SamlXmlParser parser;

    public SpMetadataParser(SamlXmlParser parser) {
        this.parser = Objects.requireNonNull(parser, "parser must not be null");
    }

    public SpMetadata parse(String metadataXml) {
        if (metadataXml == null || metadataXml.isBlank()) {
            throw misconfigured("stored SP metadata is blank");
        }
        EntityDescriptor descriptor = entityDescriptor(metadataXml);
        String entityId = descriptor.getEntityID();
        if (entityId == null || entityId.isBlank()) {
            throw misconfigured("stored SP metadata has no entityID");
        }
        SPSSODescriptor sp = descriptor.getSPSSODescriptor(SAMLConstants.SAML20P_NS);
        if (sp == null) {
            throw misconfigured("stored SP metadata has no SPSSODescriptor");
        }
        return new SpMetadata(
                entityId,
                endpoint(sp.getAssertionConsumerServices(), SamlBinding.HTTP_POST),
                endpoint(sp.getSingleLogoutServices(), SamlBinding.HTTP_REDIRECT),
                Boolean.TRUE.equals(sp.isAuthnRequestsSigned()),
                signingCertificates(sp));
    }

    private static List<String> signingCertificates(SPSSODescriptor sp) {
        return sp.getKeyDescriptors().stream()
                .filter(SpMetadataParser::isSigningKey)
                .map(KeyDescriptor::getKeyInfo)
                .filter(Objects::nonNull)
                .flatMap(info -> info.getX509Datas().stream())
                .flatMap(data -> data.getX509Certificates().stream())
                .map(X509Certificate::getValue)
                .filter(value -> value != null && !value.isBlank())
                .distinct()
                .toList();
    }

    private static boolean isSigningKey(KeyDescriptor descriptor) {
        return descriptor.getUse() == null
                || descriptor.getUse() == UsageType.SIGNING
                || descriptor.getUse() == UsageType.UNSPECIFIED;
    }

    private EntityDescriptor entityDescriptor(String metadataXml) {
        try {
            Document document = parser.parse(metadataXml.getBytes(StandardCharsets.UTF_8));
            XMLObject root = parser.unmarshal(document);
            if (root instanceof EntityDescriptor descriptor) {
                return descriptor;
            }
            throw misconfigured("stored SP metadata root element is not an EntityDescriptor");
        } catch (SamlXmlException e) {
            throw new SamlResponderException(
                    SamlErrorCodes.CLIENT_MISCONFIGURED, "stored SP metadata is not well-formed SAML metadata", e);
        }
    }

    private static String endpoint(List<? extends Endpoint> endpoints, SamlBinding preferred) {
        if (endpoints.isEmpty()) {
            return null;
        }
        Endpoint selected = endpoints.getFirst();
        for (Endpoint endpoint : endpoints) {
            if (preferred.uri().equals(endpoint.getBinding())) {
                selected = endpoint;
                break;
            }
        }
        return requireAbsoluteHttpUrl(selected.getLocation(), selected.getElementQName().getLocalPart());
    }

    private static String requireAbsoluteHttpUrl(String value, String element) {
        if (value == null || value.isBlank()) {
            throw misconfigured("stored SP metadata " + element + " has no Location");
        }
        URI uri;
        try {
            uri = new URI(value);
        } catch (URISyntaxException e) {
            throw new SamlResponderException(
                    SamlErrorCodes.CLIENT_MISCONFIGURED,
                    "stored SP metadata " + element + " Location is not a valid URI: " + value, e);
        }
        String scheme = uri.getScheme();
        boolean http = "http".equalsIgnoreCase(scheme) || "https".equalsIgnoreCase(scheme);
        if (!http || uri.getHost() == null) {
            throw misconfigured("stored SP metadata " + element + " Location must be an absolute http(s) URL: " + value);
        }
        return value;
    }

    private static SamlResponderException misconfigured(String message) {
        return new SamlResponderException(SamlErrorCodes.CLIENT_MISCONFIGURED, message);
    }
}