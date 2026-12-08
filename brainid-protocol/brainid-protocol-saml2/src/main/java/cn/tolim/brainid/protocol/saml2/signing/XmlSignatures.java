package cn.tolim.brainid.protocol.saml2.signing;

import java.io.ByteArrayOutputStream;

import cn.tolim.brainid.protocol.saml2.binding.SamlXmlException;
import cn.tolim.brainid.protocol.saml2.config.SamlOpenSaml;
import org.apache.xml.security.c14n.CanonicalizationException;
import org.apache.xml.security.c14n.Canonicalizer;
import org.apache.xml.security.c14n.InvalidCanonicalizerException;
import org.w3c.dom.Node;

public final class XmlSignatures {

    public static final String NAMESPACE = "http://www.w3.org/2000/09/xmldsig#";
    public static final String EXCLUSIVE_C14N = "http://www.w3.org/2001/10/xml-exc-c14n#";
    public static final String INCLUSIVE_C14N = "http://www.w3.org/TR/2001/REC-xml-c14n-20010315";
    public static final String ENVELOPED_SIGNATURE = "http://www.w3.org/2000/09/xmldsig#enveloped-signature";
    public static final String RSA_SHA256 = "http://www.w3.org/2001/04/xmldsig-more#rsa-sha256";
    public static final String SHA256 = "http://www.w3.org/2001/04/xmlenc#sha256";

    public static byte[] canonicalize(Node node) {
        return canonicalize(node, EXCLUSIVE_C14N);
    }

    public static byte[] canonicalize(Node node, String algorithm) {
        SamlOpenSaml.initialize();
        try {
            ByteArrayOutputStream canonical = new ByteArrayOutputStream();
            Canonicalizer.getInstance(santuarioAlgorithm(algorithm)).canonicalizeSubtree(node, canonical);
            return canonical.toByteArray();
        } catch (CanonicalizationException | InvalidCanonicalizerException e) {
            throw new SamlXmlException("cannot canonicalize SAML XML", e);
        }
    }

    public static boolean isCanonicalizationAlgorithm(String algorithm) {
        return EXCLUSIVE_C14N.equals(algorithm) || INCLUSIVE_C14N.equals(algorithm);
    }

    private static String santuarioAlgorithm(String algorithm) {
        if (EXCLUSIVE_C14N.equals(algorithm)) {
            return Canonicalizer.ALGO_ID_C14N_EXCL_OMIT_COMMENTS;
        }
        if (INCLUSIVE_C14N.equals(algorithm)) {
            return Canonicalizer.ALGO_ID_C14N_OMIT_COMMENTS;
        }
        throw new IllegalArgumentException("unsupported canonicalization algorithm: " + algorithm);
    }

    private XmlSignatures() {
    }
}