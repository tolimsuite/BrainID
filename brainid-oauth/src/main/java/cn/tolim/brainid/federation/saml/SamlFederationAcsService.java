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
import cn.tolim.brainid.communal.crypto.cert.CryptoException;
import cn.tolim.brainid.communal.crypto.cert.X509CertUtils;
import cn.tolim.brainid.communal.crypto.keystore.KeyStoreType;
import cn.tolim.brainid.communal.crypto.keystore.KeyStoreUtil;
import cn.tolim.brainid.communal.data.common.entity.WebContext;
import cn.tolim.brainid.communal.data.idm.entity.UserInfo;
import cn.tolim.brainid.communal.data.idm.service.UserInfoService;
import cn.tolim.brainid.communal.protocol.saml20.extract.ExtractPostBindingAdapter;
import cn.tolim.brainid.communal.protocol.saml20.saml.TrustResolver;
import cn.tolim.brainid.security.LoginCompletionService;
import jakarta.servlet.http.HttpServletRequest;
import cn.tolim.brainid.communal.protocol.saml20.saml.SecurityPolicyDelegate;
import net.shibboleth.shared.component.ComponentInitializationException;
import org.opensaml.core.xml.XMLObject;
import org.opensaml.messaging.context.MessageContext;
import org.opensaml.messaging.decoder.MessageDecodingException;
import org.opensaml.saml.common.binding.security.impl.MessageLifetimeSecurityHandler;
import org.opensaml.saml.common.binding.security.impl.MessageReplaySecurityHandler;
import org.opensaml.saml.saml2.core.Assertion;
import org.opensaml.saml.saml2.core.Attribute;
import org.opensaml.saml.saml2.core.AttributeStatement;
import org.opensaml.saml.saml2.core.Conditions;
import org.opensaml.saml.saml2.core.NameID;
import org.opensaml.saml.saml2.core.Response;
import org.opensaml.saml.saml2.core.StatusCode;
import org.opensaml.saml.saml2.core.Subject;
import org.opensaml.saml.saml2.core.SubjectConfirmation;
import org.opensaml.saml.saml2.core.SubjectConfirmationData;
import org.opensaml.security.SecurityException;
import org.opensaml.storage.impl.MemoryStorageService;
import org.opensaml.storage.impl.StorageServiceReplayCache;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.security.authentication.BadCredentialsException;
import org.springframework.security.core.Authentication;
import org.springframework.stereotype.Service;

import java.net.URLEncoder;
import java.nio.charset.StandardCharsets;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.util.List;
import java.util.UUID;

@Service
public class SamlFederationAcsService {

    // The columns backing a locally provisioned user cap these values.
    private static final int MAX_USERNAME_LENGTH = 100;
    private static final int MAX_EMAIL_LENGTH = 45;
    private static final int MAX_DISPLAY_NAME_LENGTH = 45;

    private static final int CLOCK_SKEW_SECONDS = 90;
    private static final int ISSUE_INSTANT_VALIDITY_SECONDS = 300;
    private static final long REPLAY_CACHE_MILLIS = 300_000L;
    private static final Duration ASSERTION_SKEW = Duration.ofSeconds(CLOCK_SKEW_SECONDS);

    private final UpstreamSamlIdpRepository idpRepository;
    private final SamlFederationRequestStore requestStore;
    private final SamlFederationProtocol protocol;
    private final UserInfoService userInfoService;
    private final NormalAuthenticationProvider authenticationProvider;
    private final LoginCompletionService loginCompletionService;
    private final AuthTokenService authTokenService;
    private final ApplicationConfig applicationConfig;
    private final Clock clock;

    public SamlFederationAcsService(UpstreamSamlIdpRepository idpRepository,
                                    SamlFederationRequestStore requestStore,
                                    SamlFederationProtocol protocol,
                                    UserInfoService userInfoService,
                                    NormalAuthenticationProvider authenticationProvider,
                                    LoginCompletionService loginCompletionService,
                                    AuthTokenService authTokenService,
                                    ApplicationConfig applicationConfig,
                                    Clock clock) {
        this.idpRepository = idpRepository;
        this.requestStore = requestStore;
        this.protocol = protocol;
        this.userInfoService = userInfoService;
        this.authenticationProvider = authenticationProvider;
        this.loginCompletionService = loginCompletionService;
        this.authTokenService = authTokenService;
        this.applicationConfig = applicationConfig;
        this.clock = clock;
    }

    public String accept(String idpId, HttpServletRequest request) {
        UpstreamSamlIdp idp = idpRepository.findEnabled(idpId);
        if (idp == null) {
            throw new ValidationException("SAML_FEDERATION_IDP_UNAVAILABLE",
                    "The federation identity provider is not available");
        }
        Response response = decode(idp, request);
        requireSuccess(response);
        SamlFederationRequest pending = consumePending(idpId, response);
        requireIssuer(idp, response);
        Assertion assertion = requireAssertion(response);
        requireConditions(assertion, pending);
        NameID nameId = requireNameId(assertion);
        requireConfirmations(assertion, pending);
        UserInfo user = linkOrProvision(idp, assertion, nameId);
        Authentication authentication = establish(user);
        String target = redirectTarget(pending);
        if (authentication.getPrincipal() instanceof SignPrincipal principal
                && principal.getTwoFactor() > 0) {
            return stepUpUrl(authentication, principal.getTwoFactor(), target);
        }
        return target;
    }

    // The MFA page reads the pending ticket from the query string, so token and target must be URL encoded.
    private String stepUpUrl(Authentication authentication, int twoFactor, String target) {
        AuthJwt authJwt = authTokenService.genAuthJwt(authentication);
        return applicationConfig.getFrontendUri() + "/login/mfa?stepUpToken="
                + urlEncode(authJwt.getToken()) + "&stepUpTwoFactor=" + twoFactor
                + "&redirect=" + urlEncode(target);
    }

    private static String urlEncode(String value) {
        return URLEncoder.encode(value, StandardCharsets.UTF_8);
    }

    private Response decode(UpstreamSamlIdp idp, HttpServletRequest request) {
        SecurityPolicyDelegate securityPolicy;
        try {
            securityPolicy = securityPolicy(idp);
        } catch (CryptoException exception) {
            throw new IllegalStateException(
                    "The trust store could not be built for identity provider " + idp.id(),
                    exception);
        }
        ExtractPostBindingAdapter extractor = new ExtractPostBindingAdapter(protocol.parserPool());
        extractor.setSecurityPolicyResolver(securityPolicy);
        try {
            MessageContext messageContext = extractor.extractSAMLMessageContext(request);
            Object message = messageContext.getMessage();
            if (!(message instanceof Response response)) {
                throw invalid();
            }
            return response;
        } catch (MessageDecodingException | SecurityException exception) {
            throw new ValidationException("SAML_FEDERATION_RESPONSE_INVALID",
                    "The SAML response is invalid", exception);
        }
    }

    private static SecurityPolicyDelegate securityPolicy(UpstreamSamlIdp idp)
            throws CryptoException {
        // The crypto facades operate on opaque JCA values that production code must not name.
        var trustStore = KeyStoreUtil.createKeyStore(KeyStoreType.JKS);
        var certificate = X509CertUtils.loadCertFromPEM(idp.signingCert());
        KeyStoreUtil.importTrustCertificate(trustStore, certificate, idp.entityId());
        String storePassword = UUID.randomUUID().toString();
        byte[] trustBytes = KeyStoreUtil.keyStore2Bytes(trustStore, storePassword);
        try {
            MessageLifetimeSecurityHandler issueInstantHandler = new MessageLifetimeSecurityHandler();
            issueInstantHandler.setClockSkew(Duration.ofSeconds(CLOCK_SKEW_SECONDS));
            issueInstantHandler.setMessageLifetime(Duration.ofSeconds(ISSUE_INSTANT_VALIDITY_SECONDS));
            issueInstantHandler.setRequiredRule(true);
            issueInstantHandler.initialize();
            MemoryStorageService storageService = new MemoryStorageService();
            storageService.setId("brainid.federation.saml.replay.storage");
            storageService.initialize();
            StorageServiceReplayCache replayCache = new StorageServiceReplayCache();
            replayCache.setId("brainid.federation.saml.replay.cache");
            replayCache.setStorage(storageService);
            replayCache.initialize();
            MessageReplaySecurityHandler replayHandler = new MessageReplaySecurityHandler();
            replayHandler.setReplayCache(replayCache);
            replayHandler.setExpires(Duration.ofMillis(REPLAY_CACHE_MILLIS));
            replayHandler.setRequiredRule(true);
            replayHandler.initialize();
            TrustResolver trustResolver = new TrustResolver(trustBytes,
                    KeyStoreType.JKS.getJavaType(), storePassword, idp.entityId(),
                    issueInstantHandler, replayHandler, "POST");
            return trustResolver.getStaticSecurityPolicyResolver();
        } catch (ComponentInitializationException exception) {
            throw new IllegalStateException(
                    "The SAML message security policy could not be built", exception);
        }
    }

    private static void requireSuccess(Response response) {
        if (response.getStatus() == null
                || response.getStatus().getStatusCode() == null
                || !StatusCode.SUCCESS.equals(response.getStatus().getStatusCode().getValue())) {
            throw invalid();
        }
    }

    private SamlFederationRequest consumePending(String idpId, Response response) {
        String inResponseTo = response.getInResponseTo() == null
                ? null : response.getInResponseTo().trim();
        if (inResponseTo == null || inResponseTo.isEmpty()) {
            throw invalid();
        }
        SamlFederationRequest pending = requestStore.consume(inResponseTo);
        if (pending == null || !pending.idpId().equals(idpId)) {
            throw new BadCredentialsException("The federation sign-in request is unknown");
        }
        return pending;
    }

    private static void requireIssuer(UpstreamSamlIdp idp, Response response) {
        if (response.getIssuer() == null
                || !idp.entityId().equals(response.getIssuer().getValue())) {
            throw invalid();
        }
    }

    private static Assertion requireAssertion(Response response) {
        if (!response.getEncryptedAssertions().isEmpty()) {
            throw invalid();
        }
        List<Assertion> assertions = response.getAssertions();
        if (assertions.size() != 1) {
            throw invalid();
        }
        return assertions.getFirst();
    }

    private void requireConditions(Assertion assertion, SamlFederationRequest pending) {
        Conditions conditions = assertion.getConditions();
        if (conditions == null) {
            throw invalid();
        }
        Instant now = clock.instant();
        Instant notBefore = conditions.getNotBefore();
        if (notBefore != null && now.plus(ASSERTION_SKEW).isBefore(notBefore)) {
            throw invalid();
        }
        Instant notOnOrAfter = conditions.getNotOnOrAfter();
        if (notOnOrAfter == null || !now.minus(ASSERTION_SKEW).isBefore(notOnOrAfter)) {
            throw invalid();
        }
        boolean audienceMatched = conditions.getAudienceRestrictions().stream()
                .flatMap(restriction -> restriction.getAudiences().stream())
                .anyMatch(audience -> pending.audience().equals(audience.getURI()));
        if (!audienceMatched) {
            throw invalid();
        }
    }

    private static NameID requireNameId(Assertion assertion) {
        Subject subject = assertion.getSubject();
        NameID nameId = subject == null ? null : subject.getNameID();
        if (nameId == null || nameId.getValue() == null || nameId.getValue().isBlank()) {
            throw invalid();
        }
        return nameId;
    }

    private void requireConfirmations(Assertion assertion, SamlFederationRequest pending) {
        Subject subject = assertion.getSubject();
        for (SubjectConfirmation confirmation : subject.getSubjectConfirmations()) {
            SubjectConfirmationData data = confirmation.getSubjectConfirmationData();
            if (data == null) {
                continue;
            }
            if (data.getRecipient() != null && !data.getRecipient().equals(pending.acsUrl())) {
                throw invalid();
            }
            Instant notOnOrAfter = data.getNotOnOrAfter();
            if (notOnOrAfter != null && !clock.instant().minus(ASSERTION_SKEW).isBefore(notOnOrAfter)) {
                throw invalid();
            }
        }
    }

    private UserInfo linkOrProvision(UpstreamSamlIdp idp, Assertion assertion, NameID nameId) {
        SamlAttributeMapping mapping = idp.attributeMapping();
        String usernameAttribute = mapping.username();
        String username = usernameAttribute == null || usernameAttribute.isBlank()
                ? nameId.getValue().trim()
                : mappedValue(assertion, usernameAttribute);
        String email = mappedValue(assertion, mapping.email());
        String displayName = mappedValue(assertion, mapping.displayName());
        requireProfileValue(username, MAX_USERNAME_LENGTH);
        requireOptionalProfileValue(email, MAX_EMAIL_LENGTH);
        requireOptionalProfileValue(displayName, MAX_DISPLAY_NAME_LENGTH);
        UserInfo user = userInfoService.findByUsernameAndInstId(username, idp.instId());
        if (user == null) {
            if (!idp.jitEnabled()) {
                throw new BadCredentialsException("The federated account is unknown");
            }
            user = provision(idp, username, email, displayName);
        }
        requireUsable(user);
        return user;
    }

    private static String mappedValue(Assertion assertion, String attributeName) {
        if (attributeName == null || attributeName.isBlank()) {
            return null;
        }
        for (AttributeStatement statement : assertion.getAttributeStatements()) {
            for (Attribute attribute : statement.getAttributes()) {
                if (!attributeName.equals(attribute.getName())
                        && !attributeName.equals(attribute.getFriendlyName())) {
                    continue;
                }
                for (XMLObject value : attribute.getAttributeValues()) {
                    String text = value.getDOM() == null
                            ? null : value.getDOM().getTextContent();
                    if (text != null && !text.isBlank()) {
                        return text.trim();
                    }
                }
            }
        }
        return null;
    }

    private static void requireProfileValue(String value, int maxLength) {
        if (value == null || value.isEmpty() || value.length() > maxLength) {
            throw invalid();
        }
    }

    private static void requireOptionalProfileValue(String value, int maxLength) {
        if (value != null && value.length() > maxLength) {
            throw invalid();
        }
    }

    private UserInfo provision(UpstreamSamlIdp idp, String username, String email,
                               String displayName) {
        UserInfo user = new UserInfo();
        user.setId(WebContext.genId());
        user.setUsername(username);
        user.setDisplayName(displayName == null ? username : displayName);
        if (email != null) {
            user.setEmail(email);
            user.setEmailVerified(1);
        }
        user.setPassword(userInfoService.randomPassword());
        user.setStatus(ConstsStatus.ACTIVE);
        user.setInstId(idp.instId());
        try {
            if (!userInfoService.insert(user)) {
                throw new IllegalStateException(
                        "The federated account could not be created: " + username);
            }
        } catch (DuplicateKeyException exception) {
            // A concurrent sign-in may have provisioned the same account first.
            UserInfo existing = userInfoService.findByUsernameAndInstId(username, idp.instId());
            if (existing == null) {
                throw exception;
            }
            return existing;
        }
        return user;
    }

    private static void requireUsable(UserInfo user) {
        if (user.getIsLocked() == ConstsStatus.LOCK) {
            throw new ValidationException("SAML_FEDERATION_USER_LOCKED",
                    "The account is locked");
        }
        if (user.getStatus() != ConstsStatus.ACTIVE) {
            throw new ValidationException("SAML_FEDERATION_USER_INACTIVE",
                    "The account is not active");
        }
    }

    private Authentication establish(UserInfo user) {
        loginCompletionService.enforceRisk(user);
        LoginCredential credential = new LoginCredential(user.getUsername(), "",
                AbstractAuthenticationProvider.AuthType.TRUSTED);
        // The upstream provider cannot complete a BrainID second factor, so the sign-in flow must ask for it.
        credential.setRequireMfa(true);
        Authentication authentication = authenticationProvider.createOnlineTicket(credential, user);
        loginCompletionService.recordLogin(user, authentication, ConstsLoginType.SAMLTRUST,
                "saml_federation");
        return authentication;
    }

    private static String redirectTarget(SamlFederationRequest pending) {
        if (pending.relayState() == null) {
            return SamlFederationProtocol.ucHome();
        }
        if (!pending.relayState().startsWith("/") || pending.relayState().startsWith("//")) {
            throw new IllegalStateException(
                    "Stored relay state is not a relative path: " + pending.relayState());
        }
        return pending.relayState();
    }

    private static ValidationException invalid() {
        return new ValidationException("SAML_FEDERATION_RESPONSE_INVALID",
                "The SAML response is invalid");
    }
}