package cn.tolim.brainid.protocol.saml2.metadata;

import java.util.Base64;
import java.util.Objects;

import javax.xml.namespace.QName;

import cn.tolim.brainid.communal.crypto.facade.CryptoFacade;
import cn.tolim.brainid.communal.crypto.signature.RsaPublicKeyJwk;
import cn.tolim.brainid.protocol.saml2.binding.SamlBinding;
import cn.tolim.brainid.protocol.saml2.binding.SamlXmlSerializer;
import cn.tolim.brainid.protocol.saml2.config.SamlOpenSaml;
import cn.tolim.brainid.protocol.saml2.config.SamlProperties;
import org.opensaml.core.xml.XMLObject;
import org.opensaml.core.xml.config.XMLObjectProviderRegistrySupport;
import org.opensaml.core.xml.io.MarshallingException;
import org.opensaml.core.xml.util.XMLObjectSupport;
import org.opensaml.saml.common.xml.SAMLConstants;
import org.opensaml.saml.saml2.metadata.EntityDescriptor;
import org.opensaml.saml.saml2.metadata.IDPSSODescriptor;
import org.opensaml.saml.saml2.metadata.KeyDescriptor;
import org.opensaml.saml.saml2.metadata.NameIDFormat;
import org.opensaml.saml.saml2.metadata.SingleLogoutService;
import org.opensaml.saml.saml2.metadata.SingleSignOnService;
import org.opensaml.security.credential.UsageType;
import org.opensaml.xmlsec.signature.Exponent;
import org.opensaml.xmlsec.signature.KeyInfo;
import org.opensaml.xmlsec.signature.KeyValue;
import org.opensaml.xmlsec.signature.Modulus;
import org.opensaml.xmlsec.signature.RSAKeyValue;
import org.w3c.dom.Element;

public final class SamlMetadataService {

    public static final String PERSISTENT_NAME_ID_FORMAT = "urn:oasis:names:tc:SAML:2.0:nameid-format:persistent";

    private final SamlProperties properties;
    private final CryptoFacade crypto;

    public SamlMetadataService(SamlProperties properties, CryptoFacade crypto) {
        this.properties = Objects.requireNonNull(properties, "properties must not be null");
        this.crypto = Objects.requireNonNull(crypto, "crypto must not be null");
        SamlOpenSaml.initialize();
    }

    public String metadata() {
        EntityDescriptor entityDescriptor = build(EntityDescriptor.DEFAULT_ELEMENT_NAME);
        entityDescriptor.setEntityID(properties.idpEntityId());
        entityDescriptor.getRoleDescriptors().add(idpDescriptor());
        try {
            Element element = XMLObjectProviderRegistrySupport.getMarshallerFactory()
                    .getMarshaller(entityDescriptor)
                    .marshall(entityDescriptor);
            return SamlXmlSerializer.serialize(element.getOwnerDocument());
        } catch (MarshallingException e) {
            throw new IllegalStateException("cannot marshal the IdP metadata", e);
        }
    }

    private IDPSSODescriptor idpDescriptor() {
        IDPSSODescriptor descriptor = build(IDPSSODescriptor.DEFAULT_ELEMENT_NAME);
        descriptor.addSupportedProtocol(SAMLConstants.SAML20P_NS);
        descriptor.getKeyDescriptors().add(signingKeyDescriptor());
        descriptor.getNameIDFormats().add(nameIdFormat());
        descriptor.getSingleSignOnServices().add(signOnService(SamlBinding.HTTP_REDIRECT));
        descriptor.getSingleSignOnServices().add(signOnService(SamlBinding.HTTP_POST));
        descriptor.getSingleLogoutServices().add(logoutService(SamlBinding.HTTP_REDIRECT));
        descriptor.getSingleLogoutServices().add(logoutService(SamlBinding.HTTP_POST));
        return descriptor;
    }

    private SingleSignOnService signOnService(SamlBinding binding) {
        SingleSignOnService service = build(SingleSignOnService.DEFAULT_ELEMENT_NAME);
        service.setBinding(binding.uri());
        service.setLocation(properties.ssoUri().toString());
        return service;
    }

    private SingleLogoutService logoutService(SamlBinding binding) {
        SingleLogoutService service = build(SingleLogoutService.DEFAULT_ELEMENT_NAME);
        service.setBinding(binding.uri());
        service.setLocation(properties.sloUri().toString());
        return service;
    }

    private static NameIDFormat nameIdFormat() {
        NameIDFormat nameIdFormat = build(NameIDFormat.DEFAULT_ELEMENT_NAME);
        nameIdFormat.setURI(PERSISTENT_NAME_ID_FORMAT);
        return nameIdFormat;
    }

    private KeyDescriptor signingKeyDescriptor() {
        RsaPublicKeyJwk jwk = crypto.signatures().publicKeyJwk(properties.signingKeyId());
        Modulus modulus = build(Modulus.DEFAULT_ELEMENT_NAME);
        modulus.setValue(Base64.getEncoder().encodeToString(jwk.modulusBytes()));
        Exponent exponent = build(Exponent.DEFAULT_ELEMENT_NAME);
        exponent.setValue(Base64.getEncoder().encodeToString(jwk.exponentBytes()));
        RSAKeyValue rsaKeyValue = build(RSAKeyValue.DEFAULT_ELEMENT_NAME);
        rsaKeyValue.setModulus(modulus);
        rsaKeyValue.setExponent(exponent);
        KeyValue keyValue = build(KeyValue.DEFAULT_ELEMENT_NAME);
        keyValue.setRSAKeyValue(rsaKeyValue);
        KeyInfo keyInfo = build(KeyInfo.DEFAULT_ELEMENT_NAME);
        keyInfo.getKeyValues().add(keyValue);
        KeyDescriptor descriptor = build(KeyDescriptor.DEFAULT_ELEMENT_NAME);
        descriptor.setUse(UsageType.SIGNING);
        descriptor.setKeyInfo(keyInfo);
        return descriptor;
    }

    @SuppressWarnings("unchecked")
    private static <T extends XMLObject> T build(QName elementName) {
        return (T) XMLObjectSupport.buildXMLObject(elementName);
    }
}