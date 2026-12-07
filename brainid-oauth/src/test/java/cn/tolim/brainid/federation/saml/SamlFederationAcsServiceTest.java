package cn.tolim.brainid.federation.saml;

import cn.tolim.brainid.communal.authentication.core.LoginCredential;
import cn.tolim.brainid.communal.authentication.core.SignPrincipal;
import cn.tolim.brainid.communal.authentication.core.jwt.AuthJwt;
import cn.tolim.brainid.communal.authentication.core.jwt.AuthTokenService;
import cn.tolim.brainid.communal.authentication.provider.AbstractAuthenticationProvider;
import cn.tolim.brainid.communal.authentication.provider.impl.NormalAuthenticationProvider;
import cn.tolim.brainid.communal.core.config.ApplicationConfig;
import cn.tolim.brainid.communal.core.constant.auth.ConstsLoginType;
import cn.tolim.brainid.communal.core.constant.auth.ConstsStatus;
import cn.tolim.brainid.communal.core.error.ValidationException;
import cn.tolim.brainid.communal.crypto.cert.X509CertUtils;
import cn.tolim.brainid.communal.crypto.keystore.KeyStoreType;
import cn.tolim.brainid.communal.crypto.keystore.KeyStoreUtil;
import cn.tolim.brainid.communal.data.idm.entity.UserInfo;
import cn.tolim.brainid.communal.data.idm.service.UserInfoService;
import cn.tolim.brainid.security.LoginCompletionService;
import cn.tolim.brainid.communal.protocol.saml20.saml.SamlBootstrap;
import net.shibboleth.shared.resolver.CriteriaSet;
import net.shibboleth.shared.xml.SerializeSupport;
import net.shibboleth.shared.xml.impl.BasicParserPool;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.mockito.InOrder;
import org.opensaml.core.xml.config.XMLObjectProviderRegistrySupport;
import org.opensaml.core.criterion.EntityIdCriterion;
import org.opensaml.core.xml.schema.XSString;
import org.opensaml.core.xml.schema.impl.XSStringBuilder;
import org.opensaml.core.xml.util.XMLObjectSupport;
import org.opensaml.saml.common.SAMLObjectContentReference;
import org.opensaml.saml.saml2.core.Assertion;
import org.opensaml.saml.saml2.core.Attribute;
import org.opensaml.saml.saml2.core.AttributeStatement;
import org.opensaml.saml.saml2.core.AttributeValue;
import org.opensaml.saml.saml2.core.Audience;
import org.opensaml.saml.saml2.core.AudienceRestriction;
import org.opensaml.saml.saml2.core.Conditions;
import org.opensaml.saml.saml2.core.Issuer;
import org.opensaml.saml.saml2.core.NameID;
import org.opensaml.saml.saml2.core.Response;
import org.opensaml.saml.saml2.core.Status;
import org.opensaml.saml.saml2.core.StatusCode;
import org.opensaml.saml.saml2.core.Subject;
import org.opensaml.saml.saml2.core.SubjectConfirmation;
import org.opensaml.saml.saml2.core.SubjectConfirmationData;
import org.opensaml.saml.saml2.core.impl.AssertionBuilder;
import org.opensaml.saml.saml2.core.impl.AttributeBuilder;
import org.opensaml.saml.saml2.core.impl.AttributeStatementBuilder;
import org.opensaml.saml.saml2.core.impl.AudienceBuilder;
import org.opensaml.saml.saml2.core.impl.AudienceRestrictionBuilder;
import org.opensaml.saml.saml2.core.impl.ConditionsBuilder;
import org.opensaml.saml.saml2.core.impl.IssuerBuilder;
import org.opensaml.saml.saml2.core.impl.NameIDBuilder;
import org.opensaml.saml.saml2.core.impl.ResponseBuilder;
import org.opensaml.saml.saml2.core.impl.StatusBuilder;
import org.opensaml.saml.saml2.core.impl.StatusCodeBuilder;
import org.opensaml.saml.saml2.core.impl.SubjectBuilder;
import org.opensaml.saml.saml2.core.impl.SubjectConfirmationBuilder;
import org.opensaml.saml.saml2.core.impl.SubjectConfirmationDataBuilder;
import org.opensaml.security.credential.Credential;
import org.opensaml.security.credential.UsageType;
import org.opensaml.security.credential.impl.KeyStoreCredentialResolver;
import org.opensaml.security.criteria.UsageCriterion;
import org.opensaml.xmlsec.signature.Signature;
import org.opensaml.xmlsec.signature.support.SignatureConstants;
import org.opensaml.xmlsec.signature.support.Signer;
import org.springframework.core.io.ClassPathResource;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.security.authentication.BadCredentialsException;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;

import java.nio.charset.StandardCharsets;
import java.security.cert.X509Certificate;
import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.ArrayDeque;
import java.util.Base64;
import java.util.Deque;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.inOrder;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

class SamlFederationAcsServiceTest {

    private static final String IDP_ENTITY_ID = "https://idp.example.test/metadata";
    private static final String BASE_URL = "https://oauth.example.test";
    private static final String SP_ENTITY_ID =
            BASE_URL + "/apis/brainid.tolim.cn/v1alpha1/sign/federation/saml/idp-1";
    private static final String ACS_URL = SP_ENTITY_ID + "/acs";
    private static final String ACS_PATH =
            "/apis/brainid.tolim.cn/v1alpha1/sign/federation/saml/idp-1/acs";
    private static final String KEYSTORE_PASSWORD = "test-keystore-password";

    private static String pemCertificate;

    private StubIdpRepository idpRepository;
    private PendingRequestStore requestStore;
    private UserInfoService userInfoService;
    private NormalAuthenticationProvider authenticationProvider;
    private LoginCompletionService completionService;
    private AuthTokenService authTokenService;
    private ApplicationConfig applicationConfig;
    private UsernamePasswordAuthenticationToken ticket;
    private SamlFederationAcsService service;

    @BeforeAll
    static void bootstrapOpenSaml() throws Exception {
        SamlBootstrap.initialize();
        pemCertificate = pemCertificate();
    }

    @BeforeEach
    void setUp() throws Exception {
        idpRepository = new StubIdpRepository(idp(true));
        requestStore = new PendingRequestStore();
        userInfoService = mock(UserInfoService.class);
        authenticationProvider = mock(NormalAuthenticationProvider.class);
        completionService = mock(LoginCompletionService.class);
        authTokenService = mock(AuthTokenService.class);
        applicationConfig = mock(ApplicationConfig.class);
        when(applicationConfig.getFrontendUri()).thenReturn("https://frontend.example");
        ticket = mock(UsernamePasswordAuthenticationToken.class);
        when(authenticationProvider.createOnlineTicket(any(), any())).thenReturn(ticket);
        service = new SamlFederationAcsService(idpRepository, requestStore, protocol(),
                userInfoService, authenticationProvider, completionService, authTokenService,
                applicationConfig, Clock.systemUTC());
    }

    @Test
    void acceptProvisionsAnUnknownUserWhenJitIsEnabled() throws Exception {
        requestStore.enqueue(pending("/apps/console"));
        when(userInfoService.findByUsernameAndInstId("sara", "inst-1")).thenReturn(null);
        when(userInfoService.randomPassword()).thenReturn("random-password");
        when(userInfoService.insert(any(UserInfo.class))).thenReturn(true);

        String target = service.accept("idp-1", acsRequest(signedSamlResponse(
                response("request-1", SP_ENTITY_ID, "sara", "sara@example.test", "Sara"))));

        assertThat(target).isEqualTo("/apps/console");
        ArgumentCaptor<UserInfo> provisioned = ArgumentCaptor.forClass(UserInfo.class);
        verify(userInfoService).insert(provisioned.capture());
        assertThat(provisioned.getValue().getUsername()).isEqualTo("sara");
        assertThat(provisioned.getValue().getInstId()).isEqualTo("inst-1");
        assertThat(provisioned.getValue().getEmail()).isEqualTo("sara@example.test");
        assertThat(provisioned.getValue().getDisplayName()).isEqualTo("Sara");
        assertThat(provisioned.getValue().getStatus()).isEqualTo(ConstsStatus.ACTIVE);
        ArgumentCaptor<LoginCredential> credential = ArgumentCaptor.forClass(LoginCredential.class);
        verify(authenticationProvider).createOnlineTicket(credential.capture(),
                eq(provisioned.getValue()));
        assertThat(credential.getValue().getAuthType())
                .isEqualTo(AbstractAuthenticationProvider.AuthType.TRUSTED);
        assertThat(credential.getValue().isRequireMfa()).isTrue();
        verify(completionService).enforceRisk(provisioned.getValue());
        verify(completionService).recordLogin(provisioned.getValue(), ticket,
                ConstsLoginType.SAMLTRUST, "saml_federation");
    }

    @Test
    void acceptRedirectsThroughTheLoginPageWhenTheTicketIsPendingTwoFactor() throws Exception {
        requestStore.enqueue(pending("/apps/console"));
        UserInfo existing = user("user-1", "sara", ConstsStatus.ACTIVE);
        when(userInfoService.findByUsernameAndInstId("sara", "inst-1")).thenReturn(existing);
        SignPrincipal principal = new SignPrincipal(existing);
        principal.setTwoFactor(2);
        UsernamePasswordAuthenticationToken pending = new UsernamePasswordAuthenticationToken(
                principal, "PASSWORD");
        when(authenticationProvider.createOnlineTicket(any(), eq(existing)))
                .thenReturn(pending);
        when(authTokenService.genAuthJwt(pending))
                .thenReturn(new AuthJwt("step-up-token", pending, 1800, "refresh-token"));

        String target = service.accept("idp-1", acsRequest(signedSamlResponse(
                response("request-1", SP_ENTITY_ID, "sara", "sara@example.test", "Sara"))));

        assertThat(target).isEqualTo("https://frontend.example/login/mfa?stepUpToken="
                + "step-up-token&stepUpTwoFactor=2&redirect=%2Fapps%2Fconsole");
        verify(authTokenService).genAuthJwt(pending);
        verify(completionService).recordLogin(existing, pending, ConstsLoginType.SAMLTRUST,
                "saml_federation");
    }

    @Test
    void acceptLinksAnExistingUserWithinTheIdentityProviderTenant() throws Exception {
        requestStore.enqueue(pending(null));
        UserInfo existing = user("user-1", "sara", ConstsStatus.ACTIVE);
        when(userInfoService.findByUsernameAndInstId("sara", "inst-1")).thenReturn(existing);

        String target = service.accept("idp-1", acsRequest(signedSamlResponse(
                response("request-1", SP_ENTITY_ID, "sara", "sara@example.test", "Sara"))));

        assertThat(target).isEqualTo(SamlFederationProtocol.ucHome());
        verify(userInfoService, never()).insert(any());
        verify(authenticationProvider).createOnlineTicket(
                any(LoginCredential.class), eq(existing));
        verify(completionService).enforceRisk(existing);
        verify(completionService).recordLogin(existing, ticket, ConstsLoginType.SAMLTRUST,
                "saml_federation");
    }

    @Test
    void acceptRecordsTheLoginOnlyAfterTheTicketIsIssued() throws Exception {
        requestStore.enqueue(pending(null));
        UserInfo existing = user("user-1", "sara", ConstsStatus.ACTIVE);
        when(userInfoService.findByUsernameAndInstId("sara", "inst-1")).thenReturn(existing);

        service.accept("idp-1", acsRequest(signedSamlResponse(
                response("request-1", SP_ENTITY_ID, "sara", "sara@example.test", "Sara"))));

        InOrder order = inOrder(completionService, authenticationProvider);
        order.verify(completionService).enforceRisk(existing);
        order.verify(authenticationProvider).createOnlineTicket(any(LoginCredential.class),
                eq(existing));
        order.verify(completionService).recordLogin(existing, ticket, ConstsLoginType.SAMLTRUST,
                "saml_federation");
    }

    @Test
    void acceptRefusesToEstablishASessionWhenRiskBlocksTheSignIn() throws Exception {
        requestStore.enqueue(pending(null));
        UserInfo existing = user("user-1", "sara", ConstsStatus.ACTIVE);
        when(userInfoService.findByUsernameAndInstId("sara", "inst-1")).thenReturn(existing);
        doThrow(new ValidationException("RISK_BLOCKED", "This sign-in was blocked"))
                .when(completionService).enforceRisk(existing);
        String samlResponse = signedSamlResponse(
                response("request-1", SP_ENTITY_ID, "sara", "sara@example.test", "Sara"));

        assertThatThrownBy(() -> service.accept("idp-1", acsRequest(samlResponse)))
                .isInstanceOfSatisfying(ValidationException.class,
                        exception -> assertThat(exception.getCode())
                                .isEqualTo("RISK_BLOCKED"));
        verify(authenticationProvider, never()).createOnlineTicket(any(), any());
        verify(completionService, never()).recordLogin(any(), any(), any(), any());
    }

    @Test
    void acceptRejectsAnUnknownUserWhenProvisioningIsDisabled() throws Exception {
        idpRepository.idp = idp(false);
        requestStore.enqueue(pending(null));
        when(userInfoService.findByUsernameAndInstId("sara", "inst-1")).thenReturn(null);

        String samlResponse = signedSamlResponse(
                response("request-1", SP_ENTITY_ID, "sara", "sara@example.test", "Sara"));

        assertThatThrownBy(() -> service.accept("idp-1", acsRequest(samlResponse)))
                .isInstanceOf(BadCredentialsException.class);
        verify(authenticationProvider, never()).createOnlineTicket(any(), any());
        verify(userInfoService, never()).insert(any());
        verifyNoInteractions(completionService);
    }

    @Test
    void acceptRejectsAReplayedResponse() throws Exception {
        requestStore.enqueue(pending(null));
        UserInfo existing = user("user-1", "sara", ConstsStatus.ACTIVE);
        when(userInfoService.findByUsernameAndInstId("sara", "inst-1")).thenReturn(existing);
        String samlResponse = signedSamlResponse(
                response("request-1", SP_ENTITY_ID, "sara", "sara@example.test", "Sara"));

        service.accept("idp-1", acsRequest(samlResponse));

        assertThatThrownBy(() -> service.accept("idp-1", acsRequest(samlResponse)))
                .isInstanceOf(BadCredentialsException.class);
        verify(authenticationProvider).createOnlineTicket(any(LoginCredential.class),
                eq(existing));
    }

    @Test
    void acceptRejectsAResponseWithATamperedSignature() throws Exception {
        requestStore.enqueue(pending(null));
        String signed = signedResponseXml(
                response("request-1", SP_ENTITY_ID, "sara", "sara@example.test", "Sara"));
        String tampered = signed.replace(">sara<", ">eve<");

        assertThatThrownBy(() -> service.accept("idp-1",
                acsRequest(Base64.getEncoder().encodeToString(
                        tampered.getBytes(StandardCharsets.UTF_8)))))
                .isInstanceOfSatisfying(ValidationException.class,
                        exception -> assertThat(exception.getCode())
                                .isEqualTo("SAML_FEDERATION_RESPONSE_INVALID"));
        verify(authenticationProvider, never()).createOnlineTicket(any(), any());
    }

    @Test
    void acceptRejectsAnAssertionForAnotherAudience() throws Exception {
        requestStore.enqueue(new SamlFederationRequest("request-1", "idp-1",
                "https://other.example.test/metadata", ACS_URL, null));

        String samlResponse = signedSamlResponse(
                response("request-1", SP_ENTITY_ID, "sara", "sara@example.test", "Sara"));

        assertThatThrownBy(() -> service.accept("idp-1", acsRequest(samlResponse)))
                .isInstanceOfSatisfying(ValidationException.class,
                        exception -> assertThat(exception.getCode())
                                .isEqualTo("SAML_FEDERATION_RESPONSE_INVALID"));
        verify(authenticationProvider, never()).createOnlineTicket(any(), any());
    }

    @Test
    void acceptRejectsAnUnknownIdentityProvider() {
        idpRepository.idp = null;

        assertThatThrownBy(() -> service.accept("idp-1", acsRequest("ignored")))
                .isInstanceOfSatisfying(ValidationException.class,
                        exception -> assertThat(exception.getCode())
                                .isEqualTo("SAML_FEDERATION_IDP_UNAVAILABLE"));
        verifyNoInteractions(completionService);
    }

    @Test
    void acceptRejectsAnInactiveUser() throws Exception {
        requestStore.enqueue(pending(null));
        when(userInfoService.findByUsernameAndInstId("sara", "inst-1"))
                .thenReturn(user("user-1", "sara", ConstsStatus.INACTIVE));

        String samlResponse = signedSamlResponse(
                response("request-1", SP_ENTITY_ID, "sara", "sara@example.test", "Sara"));

        assertThatThrownBy(() -> service.accept("idp-1", acsRequest(samlResponse)))
                .isInstanceOfSatisfying(ValidationException.class,
                        exception -> assertThat(exception.getCode())
                                .isEqualTo("SAML_FEDERATION_USER_INACTIVE"));
        verify(authenticationProvider, never()).createOnlineTicket(any(), any());
        verifyNoInteractions(completionService);
    }

    private static SamlFederationProtocol protocol() throws Exception {
        BasicParserPool parserPool = new BasicParserPool();
        parserPool.initialize();
        return new SamlFederationProtocol(parserPool,
                new SamlFederationProtocol.HTTPRedirectSignEncoder());
    }

    private static UpstreamSamlIdp idp(boolean jitEnabled) {
        return new UpstreamSamlIdp("idp-1", "inst-1", "Corporate IdP", IDP_ENTITY_ID,
                "https://idp.example.test/oauth", null, pemCertificate,
                "urn:oasis:names:tc:SAML:2.0:nameid-format:persistent",
                new SamlAttributeMapping("uid", "mail", "displayName"), jitEnabled,
                UpstreamSamlIdp.ENABLED);
    }

    private static SamlFederationRequest pending(String relayState) {
        return new SamlFederationRequest("request-1", "idp-1", SP_ENTITY_ID, ACS_URL, relayState);
    }

    private static MockHttpServletRequest acsRequest(String samlResponse) {
        MockHttpServletRequest request = new MockHttpServletRequest("POST", ACS_PATH);
        request.setScheme("https");
        request.setServerName("oauth.example.test");
        request.setServerPort(443);
        request.addParameter("SAMLResponse", samlResponse);
        return request;
    }

    private static Response response(String inResponseTo, String audience, String uid,
                                     String mail, String displayName) {
        Response response = new ResponseBuilder().buildObject();
        response.setID("response-1");
        response.setIssueInstant(Instant.now());
        response.setInResponseTo(inResponseTo);
        response.setDestination(ACS_URL);
        response.setIssuer(issuer());
        response.setStatus(successStatus());
        response.getAssertions().add(assertion(audience, uid, mail, displayName));
        return response;
    }

    private static Assertion assertion(String audience, String uid, String mail,
                                       String displayName) {
        Assertion assertion = new AssertionBuilder().buildObject();
        assertion.setID("assertion-1");
        assertion.setIssueInstant(Instant.now());
        assertion.setIssuer(issuer());
        assertion.setSubject(subject());
        assertion.setConditions(conditions(audience));
        assertion.getAttributeStatements().add(attributeStatement(uid, mail, displayName));
        return assertion;
    }

    private static Subject subject() {
        Subject subject = new SubjectBuilder().buildObject();
        NameID nameId = new NameIDBuilder().buildObject();
        nameId.setValue("nameid@example.test");
        nameId.setFormat("urn:oasis:names:tc:SAML:2.0:nameid-format:persistent");
        subject.setNameID(nameId);
        SubjectConfirmation confirmation = new SubjectConfirmationBuilder().buildObject();
        confirmation.setMethod(SubjectConfirmation.METHOD_BEARER);
        SubjectConfirmationData data = new SubjectConfirmationDataBuilder().buildObject();
        data.setRecipient(ACS_URL);
        data.setNotOnOrAfter(Instant.now().plusSeconds(300));
        confirmation.setSubjectConfirmationData(data);
        subject.getSubjectConfirmations().add(confirmation);
        return subject;
    }

    private static Conditions conditions(String audience) {
        Conditions conditions = new ConditionsBuilder().buildObject();
        conditions.setNotBefore(Instant.now().minusSeconds(60));
        conditions.setNotOnOrAfter(Instant.now().plusSeconds(300));
        AudienceRestriction restriction = new AudienceRestrictionBuilder().buildObject();
        Audience audienceObject = new AudienceBuilder().buildObject();
        audienceObject.setURI(audience);
        restriction.getAudiences().add(audienceObject);
        conditions.getAudienceRestrictions().add(restriction);
        return conditions;
    }

    private static AttributeStatement attributeStatement(String uid, String mail,
                                                        String displayName) {
        AttributeStatement statement = new AttributeStatementBuilder().buildObject();
        statement.getAttributes().add(attribute("uid", uid));
        statement.getAttributes().add(attribute("mail", mail));
        statement.getAttributes().add(attribute("displayName", displayName));
        return statement;
    }

    private static Attribute attribute(String name, String value) {
        Attribute attribute = new AttributeBuilder().buildObject();
        attribute.setName(name);
        XSString attributeValue = new XSStringBuilder().buildObject(
                AttributeValue.DEFAULT_ELEMENT_NAME, XSString.TYPE_NAME);
        attributeValue.setValue(value);
        attribute.getAttributeValues().add(attributeValue);
        return attribute;
    }

    private static Issuer issuer() {
        Issuer issuer = new IssuerBuilder().buildObject();
        issuer.setValue(IDP_ENTITY_ID);
        return issuer;
    }

    private static Status successStatus() {
        StatusCode statusCode = new StatusCodeBuilder().buildObject();
        statusCode.setValue(StatusCode.SUCCESS);
        Status status = new StatusBuilder().buildObject();
        status.setStatusCode(statusCode);
        return status;
    }

    private static String signedSamlResponse(Response response) throws Exception {
        return Base64.getEncoder().encodeToString(
                signedResponseXml(response).getBytes(StandardCharsets.UTF_8));
    }

    private static String signedResponseXml(Response response) throws Exception {
        Credential credential = signingCredential();
        Signature signature = (Signature) XMLObjectSupport.buildXMLObject(
                Signature.DEFAULT_ELEMENT_NAME);
        signature.setSigningCredential(credential);
        signature.setSignatureAlgorithm(SignatureConstants.ALGO_ID_SIGNATURE_RSA_SHA256);
        signature.setCanonicalizationAlgorithm(SignatureConstants.ALGO_ID_C14N_EXCL_OMIT_COMMENTS);
        SAMLObjectContentReference reference = new SAMLObjectContentReference(response);
        reference.setDigestAlgorithm(SignatureConstants.ALGO_ID_DIGEST_SHA256);
        signature.getContentReferences().add(reference);
        response.setSignature(signature);
        XMLObjectProviderRegistrySupport.getMarshallerFactory().getMarshaller(response)
                .marshall(response);
        Signer.signObject(signature);
        return SerializeSupport.nodeToString(response.getDOM());
    }

    private static Credential signingCredential() throws Exception {
        var store = KeyStoreUtil.loadKeyStore(new ClassPathResource("keystore/test-idp.jks"),
                KEYSTORE_PASSWORD.toCharArray(), KeyStoreType.JKS);
        KeyStoreCredentialResolver resolver = new KeyStoreCredentialResolver(store,
                Map.of("test-idp", KEYSTORE_PASSWORD));
        CriteriaSet criteriaSet = new CriteriaSet();
        criteriaSet.add(new EntityIdCriterion("test-idp"));
        criteriaSet.add(new UsageCriterion(UsageType.SIGNING));
        return resolver.resolveSingle(criteriaSet);
    }

    private static String pemCertificate() throws Exception {
        var store = KeyStoreUtil.loadKeyStore(new ClassPathResource("keystore/test-idp.jks"),
                KEYSTORE_PASSWORD.toCharArray(), KeyStoreType.JKS);
        X509Certificate certificate = (X509Certificate)
                KeyStoreUtil.getCertificate(store, "test-idp");
        return "-----BEGIN CERTIFICATE-----\n"
                + Base64.getMimeEncoder(64, new byte[]{'\n'})
                .encodeToString(X509CertUtils.getCertEncodedDer(certificate))
                + "\n-----END CERTIFICATE-----";
    }

    private static UserInfo user(String id, String username, int status) {
        UserInfo user = new UserInfo();
        user.setId(id);
        user.setUsername(username);
        user.setInstId("inst-1");
        user.setStatus(status);
        return user;
    }

    private static final class StubIdpRepository implements UpstreamSamlIdpRepository {

        private UpstreamSamlIdp idp;

        private StubIdpRepository(UpstreamSamlIdp idp) {
            this.idp = idp;
        }

        @Override
        public UpstreamSamlIdp findEnabled(String id) {
            return idp != null && idp.id().equals(id) ? idp : null;
        }
    }

    private static final class PendingRequestStore implements SamlFederationRequestStore {

        private final Deque<SamlFederationRequest> pending = new ArrayDeque<>();

        private void enqueue(SamlFederationRequest request) {
            pending.add(request);
        }

        @Override
        public void save(SamlFederationRequest request, int ttlSeconds) {
        }

        @Override
        public SamlFederationRequest consume(String requestId) {
            SamlFederationRequest next = pending.peek();
            if (next == null || !next.requestId().equals(requestId)) {
                return null;
            }
            return pending.poll();
        }
    }
}