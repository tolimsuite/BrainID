package cn.tolim.brainid.wsfed;

import cn.tolim.brainid.communal.crypto.keystore.KeyStoreLoader;
import cn.tolim.brainid.communal.data.common.entity.WebConstants;
import cn.tolim.brainid.communal.data.idm.entity.UserInfo;
import cn.tolim.brainid.communal.protocol.saml20.saml.SamlBootstrap;
import net.shibboleth.shared.resolver.CriteriaSet;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;
import org.opensaml.core.xml.config.XMLObjectProviderRegistrySupport;
import org.opensaml.core.criterion.EntityIdCriterion;
import org.opensaml.saml.saml2.core.Assertion;
import org.opensaml.security.credential.Credential;
import org.opensaml.security.credential.UsageType;
import org.opensaml.security.credential.impl.KeyStoreCredentialResolver;
import org.opensaml.security.criteria.UsageCriterion;
import org.opensaml.xmlsec.signature.support.SignatureValidator;
import org.springframework.core.io.ClassPathResource;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.mock.web.MockHttpSession;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.web.context.request.RequestContextHolder;
import org.springframework.web.context.request.ServletRequestAttributes;
import org.springframework.web.server.ResponseStatusException;
import org.w3c.dom.Document;
import org.w3c.dom.Element;
import org.xml.sax.InputSource;

import javax.xml.parsers.DocumentBuilderFactory;
import java.io.StringReader;
import java.util.List;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class SamlWsFedTokenIssuerTest {

    private static final String ISSUER = "https://issuer.example.test/saml";

    private static final String REALM = "https://rp.example";

    private static final String REPLY = "https://rp.example/callback";

    private static final String KEYSTORE_PASSWORD = "test-keystore-password";

    private static final String KEYSTORE_ALIAS = "test-idp";

    @BeforeAll
    static void bootstrapOpenSaml() {
        SamlBootstrap.initialize();
    }

    @AfterEach
    void resetRequestContext() {
        RequestContextHolder.resetRequestAttributes();
    }

    @Test
    void issuesSignedSamlAssertionWrappedInRequestSecurityTokenResponse() throws Exception {
        signInSession();
        SamlWsFedTokenIssuer issuer = new SamlWsFedTokenIssuer(loadedKeyStore(), ISSUER, 90);

        String wresult = issuer.issue(
                WsFedRequest.parse("wsignin1.0", REALM, REPLY, "state-1", null), user());

        assertThat(wresult)
                .startsWith("<t:RequestSecurityTokenResponse "
                        + "xmlns:t=\"http://schemas.xmlsoap.org/ws/2005/02/trust\">")
                .contains("<t:TokenType>urn:oasis:names:tc:SAML:2.0:assertion</t:TokenType>")
                .contains("<t:RequestedSecurityToken>")
                .contains("<t:RequestedSecurityToken><saml2:Assertion")
                .contains("<ds:Signature")
                .contains("<ds:Reference URI=\"#BRAINID_")
                .contains("Algorithm=\"http://www.w3.org/2001/04/xmlenc#sha256\"")
                .contains("<saml2:Issuer")
                .contains(ISSUER)
                .contains("<saml2:NameID")
                .contains("alice")
                .contains("<saml2:Audience>" + REALM + "</saml2:Audience>")
                .contains("Recipient=\"" + REPLY + "\"")
                .contains("Alice")
                .endsWith("</t:RequestedSecurityToken></t:RequestSecurityTokenResponse>");

        DocumentBuilderFactory documentBuilderFactory = DocumentBuilderFactory.newInstance();
        documentBuilderFactory.setNamespaceAware(true);
        Document document = documentBuilderFactory.newDocumentBuilder()
                .parse(new InputSource(new StringReader(wresult)));
        assertThat(document.getDocumentElement().getLocalName())
                .isEqualTo("RequestSecurityTokenResponse");
        assertThat(document.getElementsByTagNameNS(
                "urn:oasis:names:tc:SAML:2.0:assertion", "Audience").getLength())
                .isEqualTo(1);

        Element assertionElement = (Element) document.getElementsByTagNameNS(
                "urn:oasis:names:tc:SAML:2.0:assertion", "Assertion").item(0);
        Assertion assertion = (Assertion) XMLObjectProviderRegistrySupport.getUnmarshallerFactory()
                .getUnmarshaller(assertionElement).unmarshall(assertionElement);
        SignatureValidator.validate(assertion.getSignature(), signingCredential());
    }

    @Test
    void refusesToIssueWhenTheSigningKeystoreIsNotLoaded() {
        SamlWsFedTokenIssuer issuer =
                new SamlWsFedTokenIssuer(new KeyStoreLoader(), ISSUER, 90);

        assertThatThrownBy(() -> issuer.issue(
                WsFedRequest.parse("wsignin1.0", REALM, REPLY, null, null), user()))
                .isInstanceOfSatisfying(ResponseStatusException.class, exception -> {
                    assertThat(exception.getStatusCode().value()).isEqualTo(501);
                    assertThat(exception.getReason()).contains("not configured");
                });
    }

    private static void signInSession() {
        MockHttpSession session = new MockHttpSession();
        session.setAttribute(WebConstants.AUTHENTICATION,
                new UsernamePasswordAuthenticationToken("alice", "N/A", List.of()));
        MockHttpServletRequest request = new MockHttpServletRequest();
        request.setSession(session);
        RequestContextHolder.setRequestAttributes(new ServletRequestAttributes(request));
    }

    private static KeyStoreLoader loadedKeyStore() {
        KeyStoreLoader keyStoreLoader = new KeyStoreLoader();
        keyStoreLoader.setKeystoreFile(new ClassPathResource("keystore/test-idp.jks"));
        keyStoreLoader.setKeystorePassword(KEYSTORE_PASSWORD);
        keyStoreLoader.setKeystoreType("JKS");
        keyStoreLoader.setAlias(KEYSTORE_ALIAS);
        keyStoreLoader.afterPropertiesSet();
        return keyStoreLoader;
    }

    private static Credential signingCredential() throws Exception {
        KeyStoreCredentialResolver credentialResolver = loadedKeyStore().withKeyStore(
                store -> new KeyStoreCredentialResolver(store,
                        Map.of(KEYSTORE_ALIAS, KEYSTORE_PASSWORD)));
        CriteriaSet criteriaSet = new CriteriaSet();
        criteriaSet.add(new EntityIdCriterion(KEYSTORE_ALIAS));
        criteriaSet.add(new UsageCriterion(UsageType.SIGNING));
        return credentialResolver.resolveSingle(criteriaSet);
    }

    private static UserInfo user() {
        UserInfo user = new UserInfo();
        user.setId("user-1");
        user.setUsername("alice");
        user.setInstId("inst-1");
        user.setDisplayName("Alice");
        user.setEmail("alice@example.test");
        return user;
    }
}