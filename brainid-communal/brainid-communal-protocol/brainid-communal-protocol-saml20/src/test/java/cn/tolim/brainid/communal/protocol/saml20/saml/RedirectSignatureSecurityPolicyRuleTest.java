package cn.tolim.brainid.communal.protocol.saml20.saml;

import cn.tolim.brainid.communal.protocol.saml20.extract.JakartaHttpServletRequestAdapter;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.opensaml.common.binding.BasicSAMLMessageContext;
import org.opensaml.ws.security.SecurityPolicyException;
import org.opensaml.xml.security.CriteriaSet;
import org.opensaml.xml.security.keyinfo.KeyInfoCredentialResolver;
import org.opensaml.xml.signature.Signature;
import org.opensaml.xml.signature.SignatureConstants;
import org.opensaml.xml.signature.SignatureTrustEngine;
import org.springframework.mock.web.MockHttpServletRequest;

import java.net.URLEncoder;
import java.nio.charset.StandardCharsets;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class RedirectSignatureSecurityPolicyRuleTest {

    private static final String ALGORITHM = SignatureConstants.ALGO_ID_SIGNATURE_RSA_SHA256;

    private RecordingTrustEngine trustEngine;
    private RedirectSignatureSecurityPolicyRule rule;
    private BasicSAMLMessageContext messageContext;

    @BeforeEach
    void setUp() {
        trustEngine = new RecordingTrustEngine();
        rule = new RedirectSignatureSecurityPolicyRule(trustEngine);
        messageContext = new BasicSAMLMessageContext();
        messageContext.setInboundMessageIssuer("https://idp.example");
    }

    @Test
    void validatesCanonicalRedirectQueryIncludingRelayState() throws Exception {
        MockHttpServletRequest request = signedRequest(
                "SAMLRequest=request%2Bvalue&RelayState=relay%2Bvalue");
        messageContext.setInboundMessageTransport(new JakartaHttpServletRequestAdapter(request));

        rule.evaluate(messageContext);

        assertThat(trustEngine.content)
                .isEqualTo("SAMLRequest=request%2Bvalue&RelayState=relay%2Bvalue&SigAlg="
                        + encodedAlgorithm());
        assertThat(trustEngine.algorithm).isEqualTo(ALGORITHM);
        assertThat(messageContext.isInboundSAMLMessageAuthenticated()).isTrue();
    }

    @Test
    void rejectsRedirectMessageWithoutSignature() {
        MockHttpServletRequest request = new MockHttpServletRequest("GET", "/logout/saml");
        request.setQueryString("SAMLRequest=request");
        messageContext.setInboundMessageTransport(new JakartaHttpServletRequestAdapter(request));

        assertThatThrownBy(() -> rule.evaluate(messageContext))
                .isInstanceOf(SecurityPolicyException.class);
    }

    @Test
    void rejectsRedirectMessageWithWeakSignatureAlgorithm() {
        MockHttpServletRequest request = new MockHttpServletRequest("GET", "/logout/saml");
        request.setQueryString("SAMLRequest=request&SigAlg=weak&Signature=c2ln");
        request.setParameter("SigAlg", "http://www.w3.org/2000/09/xmldsig#rsa-sha1");
        request.setParameter("Signature", "c2ln");
        messageContext.setInboundMessageTransport(new JakartaHttpServletRequestAdapter(request));

        assertThatThrownBy(() -> rule.evaluate(messageContext))
                .isInstanceOf(SecurityPolicyException.class);
    }

    @Test
    void rejectsInvalidRedirectSignature() {
        trustEngine.valid = false;
        MockHttpServletRequest request = signedRequest("SAMLRequest=request");
        messageContext.setInboundMessageTransport(new JakartaHttpServletRequestAdapter(request));

        assertThatThrownBy(() -> rule.evaluate(messageContext))
                .isInstanceOf(SecurityPolicyException.class);
    }

    private MockHttpServletRequest signedRequest(String signedParameters) {
        MockHttpServletRequest request = new MockHttpServletRequest("GET", "/logout/saml");
        request.setQueryString(signedParameters + "&SigAlg=" + encodedAlgorithm() + "&Signature=c2ln");
        request.setParameter("SigAlg", ALGORITHM);
        request.setParameter("Signature", "c2ln");
        return request;
    }

    private String encodedAlgorithm() {
        return URLEncoder.encode(ALGORITHM, StandardCharsets.UTF_8);
    }

    private static final class RecordingTrustEngine implements SignatureTrustEngine {
        private String content;
        private String algorithm;
        private boolean valid = true;

        @Override
        public KeyInfoCredentialResolver getKeyInfoResolver() {
            return null;
        }

        @Override
        public boolean validate(byte[] signature, byte[] content, String algorithm,
                                CriteriaSet trustBasisCriteria,
                                org.opensaml.xml.security.credential.Credential candidateCredential) {
            this.content = new String(content, StandardCharsets.UTF_8);
            this.algorithm = algorithm;
            return valid;
        }

        @Override
        public boolean validate(Signature token, CriteriaSet trustBasisCriteria) {
            return false;
        }
    }
}
