package cn.tolim.brainid.communal.protocol.saml20.saml;

import org.opensaml.core.xml.config.XMLObjectProviderRegistrySupport;
import org.opensaml.core.xml.io.MarshallingException;
import org.opensaml.core.xml.util.XMLObjectSupport;
import org.opensaml.saml.common.SAMLObjectContentReference;
import org.opensaml.saml.common.SignableSAMLObject;
import org.opensaml.security.SecurityException;
import org.opensaml.security.credential.Credential;
import org.opensaml.xmlsec.keyinfo.impl.X509KeyInfoGeneratorFactory;
import org.opensaml.xmlsec.signature.Signature;
import org.opensaml.xmlsec.signature.support.SignatureConstants;
import org.opensaml.xmlsec.signature.support.SignatureException;
import org.opensaml.xmlsec.signature.support.Signer;

public final class XmlSigningSupport {

    private XmlSigningSupport() {
    }

    public static void sign(SignableSAMLObject samlObject, Credential credential,
                            String signatureAlgorithm, String digestAlgorithm)
            throws SecurityException {
        Signature signature = (Signature) XMLObjectSupport.buildXMLObject(
                Signature.DEFAULT_ELEMENT_NAME);
        signature.setCanonicalizationAlgorithm(SignatureConstants.ALGO_ID_C14N_EXCL_OMIT_COMMENTS);
        signature.setSignatureAlgorithm(signatureAlgorithm);
        signature.setSigningCredential(credential);

        X509KeyInfoGeneratorFactory keyInfoGeneratorFactory = new X509KeyInfoGeneratorFactory();
        keyInfoGeneratorFactory.setEmitEntityCertificate(true);
        if (keyInfoGeneratorFactory.handles(credential)) {
            signature.setKeyInfo(keyInfoGeneratorFactory.newInstance().generate(credential));
        }

        SAMLObjectContentReference contentReference = new SAMLObjectContentReference(samlObject);
        contentReference.setDigestAlgorithm(digestAlgorithm);
        signature.getContentReferences().add(contentReference);

        samlObject.setSignature(signature);
        try {
            XMLObjectProviderRegistrySupport.getMarshallerFactory()
                    .getMarshaller(samlObject).marshall(samlObject);
            Signer.signObject(signature);
        } catch (MarshallingException | SignatureException e) {
            throw new SecurityException("Unable to sign the SAML object", e);
        }
    }
}