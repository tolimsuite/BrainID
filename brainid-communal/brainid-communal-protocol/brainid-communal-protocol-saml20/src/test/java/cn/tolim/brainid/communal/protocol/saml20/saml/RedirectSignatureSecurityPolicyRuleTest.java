package cn.tolim.brainid.communal.protocol.saml20.saml;

import cn.tolim.brainid.communal.protocol.saml20.extract.SamlHttpRequestContext;
import net.shibboleth.shared.resolver.CriteriaSet;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.opensaml.messaging.context.MessageContext;
import org.opensaml.messaging.handler.MessageHandlerException;
import org.opensaml.saml.common.messaging.context.SAMLPeerEntityContext;
import org.opensaml.security.SecurityException;
import org.opensaml.security.credential.Credential;
import org.opensaml.xmlsec.keyinfo.KeyInfoCredentialResolver;
import org.opensaml.xmlsec.signature.Signature;
import org.opensaml.xmlsec.signature.support.SignatureConstants;
import org.opensaml.xmlsec.signature.support.SignatureTrustEngine;
import org.springframework.mock.web.MockHttpServletRequest;

import java.net.URLEncoder;
import java.nio.charset.StandardCharsets;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class RedirectSignatureSecurityPolicyRuleTest {

    private static final String ALGORITHM = SignatureConstants.ALGO_ID_SIGNATURE_RSA_SHA256;

    private RecordingTrustEngine trustEngine;
    private RedirectSignatureSecurityPolicyRule rule;
    private MessageContext messageContext;

    @BeforeEach
    void setUp() {
        trustEngine = new RecordingTrustEngine();
        rule = new RedirectSignatureSecurityPolicyRule(trustEngine);
        messageContext = new MessageContext();
        messageContext.ensureSubcontext(SAMLPeerEntityContext.class)
                .setEntityId("https://idp.example");
    }

    @Test
    void validatesCanonicalRedirectQueryIncludingRelayState() throws Exception {
        MockHttpServletRequest request = signedRequest(
                "SAMLRequest=request%2Bvalue&RelayState=relay%2Bvalue");
        messageContext.addSubcontext(new SamlHttpRequestContext(request), true);

        rule.invoke(messageContext);

        assertThat(trustEngine.content)
                .isEqualTo("SAMLRequest=request%2Bvalue&RelayState=relay%2Bvalue&SigAlg="
                        + encodedAlgorithm());
        assertThat(trustEngine.algorithm).isEqualTo(ALGORITHM);
        assertThat(messageContext.ensureSubcontext(SAMLPeerEntityContext.class).isAuthenticated())
                .isTrue();
    }

    @Test
    void rejectsRedirectMessageWithoutSignature() {
        MockHttpServletRequest request = new MockHttpServletRequest("GET", "/logout/saml");
        request.setQueryString("SAMLRequest=request");
        messageContext.addSubcontext(new SamlHttpRequestContext(request), true);

        assertThatThrownBy(() -> rule.invoke(messageContext))
                .isInstanceOf(MessageHandlerException.class);
    }

    @Test
    void rejectsRedirectMessageWithWeakSignatureAlgorithm() {
        MockHttpServletRequest request = new MockHttpServletRequest("GET", "/logout/saml");
        request.setQueryString("SAMLRequest=request&SigAlg=weak&Signature=c2ln");
        request.setParameter("SigAlg", "http://www.w3.org/2000/09/xmldsig#rsa-sha1");
        request.setParameter("Signature", "c2ln");
        messageContext.addSubcontext(new SamlHttpRequestContext(request), true);

        assertThatThrownBy(() -> rule.invoke(messageContext))
                .isInstanceOf(MessageHandlerException.class);
    }

    @Test
    void rejectsInvalidRedirectSignature() {
        trustEngine.valid = false;
        MockHttpServletRequest request = signedRequest("SAMLRequest=request");
        messageContext.addSubcontext(new SamlHttpRequestContext(request), true);

        assertThatThrownBy(() -> rule.invoke(messageContext))
                .isInstanceOf(MessageHandlerException.class);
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
                                CriteriaSet trustBasisCriteria, Credential candidateCredential)
                throws SecurityException {
            this.content = new String(content, StandardCharsets.UTF_8);
            this.algorithm = algorithm;
            return valid;
        }

        @Override
        public boolean validate(Signature token, CriteriaSet trustBasisCriteria)
                throws SecurityException {
            return false;
        }
    }
}