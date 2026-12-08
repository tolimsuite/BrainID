package cn.tolim.brainid.protocol.saml2.response;

import javax.xml.namespace.QName;

import cn.tolim.brainid.communal.crypto.facade.CryptoFacade;
import cn.tolim.brainid.protocol.saml2.config.SamlOpenSaml;
import cn.tolim.brainid.protocol.saml2.error.SamlStatus;
import org.opensaml.core.xml.XMLObject;
import org.opensaml.core.xml.config.XMLObjectProviderRegistrySupport;
import org.opensaml.core.xml.io.MarshallingException;
import org.opensaml.core.xml.util.XMLObjectSupport;
import org.opensaml.saml.saml2.core.Issuer;
import org.opensaml.saml.saml2.core.Status;
import org.opensaml.saml.saml2.core.StatusCode;
import org.w3c.dom.Element;

final class SamlObjects {

    private static final int ID_BYTES = 20;

    static <T extends XMLObject> T build(QName elementName) {
        SamlOpenSaml.initialize();
        @SuppressWarnings("unchecked")
        T object = (T) XMLObjectSupport.buildXMLObject(elementName);
        return object;
    }

    static String newId(CryptoFacade crypto) {
        return "_" + crypto.randomTokens().base64Url(ID_BYTES);
    }

    static Issuer issuer(String entityId) {
        Issuer issuer = build(Issuer.DEFAULT_ELEMENT_NAME);
        issuer.setValue(entityId);
        return issuer;
    }

    static Status successStatus() {
        StatusCode code = build(StatusCode.DEFAULT_ELEMENT_NAME);
        code.setValue(SamlStatus.SUCCESS);
        Status status = build(Status.DEFAULT_ELEMENT_NAME);
        status.setStatusCode(code);
        return status;
    }

    static Element marshall(XMLObject object) {
        try {
            return XMLObjectProviderRegistrySupport.getMarshallerFactory().getMarshaller(object).marshall(object);
        } catch (MarshallingException e) {
            throw new IllegalStateException("cannot marshal a SAML message", e);
        }
    }

    private SamlObjects() {
    }
}