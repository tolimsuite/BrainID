package cn.tolim.brainid.sso.federation.oidc;

import cn.tolim.brainid.communal.authentication.core.LoginCredential;
import cn.tolim.brainid.communal.authentication.core.SignPrincipal;
import cn.tolim.brainid.communal.authentication.core.jwt.AuthJwt;
import cn.tolim.brainid.communal.authentication.core.jwt.AuthTokenService;
import cn.tolim.brainid.communal.authentication.provider.AbstractAuthenticationProvider;
import cn.tolim.brainid.communal.authentication.provider.impl.NormalAuthenticationProvider;
import cn.tolim.brainid.communal.core.api.ApiVersion;
import cn.tolim.brainid.communal.core.config.ApplicationConfig;
import cn.tolim.brainid.communal.core.constant.auth.ConstsLoginType;
import cn.tolim.brainid.communal.core.error.NotFoundException;
import cn.tolim.brainid.communal.core.error.ValidationException;
import cn.tolim.brainid.communal.crypto.CryptoFacade;
import cn.tolim.brainid.communal.data.common.entity.WebContext;
import cn.tolim.brainid.communal.data.idm.entity.UserInfo;
import cn.tolim.brainid.communal.data.organization.entity.Institutions;
import cn.tolim.brainid.sso.security.LoginCompletionService;
import jakarta.servlet.http.HttpServletRequest;
import org.apache.commons.lang3.StringUtils;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.security.core.Authentication;
import org.springframework.stereotype.Service;
import org.springframework.web.util.UriComponentsBuilder;

import java.net.URI;
import java.net.URLEncoder;
import java.nio.charset.StandardCharsets;
import java.util.Base64;
import java.util.LinkedHashMap;
import java.util.Map;

@Service
public class FederationOidcService {

    private static final int TOKEN_BYTES = 32;

    private final FederationOidcIdpRepository idpRepository;
    private final FederationOidcStateStore stateStore;
    private final FederationOidcClient client;
    private final OidcIdTokenVerifier idTokenVerifier;
    private final FederatedUserProvisioner provisioner;
    private final NormalAuthenticationProvider authenticationProvider;
    private final LoginCompletionService loginCompletionService;
    private final AuthTokenService authTokenService;
    private final ApplicationConfig applicationConfig;
    private final String ucUri;

    public FederationOidcService(FederationOidcIdpRepository idpRepository,
                                 FederationOidcStateStore stateStore,
                                 FederationOidcClient client,
                                 OidcIdTokenVerifier idTokenVerifier,
                                 FederatedUserProvisioner provisioner,
                                 NormalAuthenticationProvider authenticationProvider,
                                 LoginCompletionService loginCompletionService,
                                 AuthTokenService authTokenService,
                                 ApplicationConfig applicationConfig,
                                 @Value("${brainid.server.uc.uri:}") String ucUri) {
        this.idpRepository = idpRepository;
        this.stateStore = stateStore;
        this.client = client;
        this.idTokenVerifier = idTokenVerifier;
        this.provisioner = provisioner;
        this.authenticationProvider = authenticationProvider;
        this.loginCompletionService = loginCompletionService;
        this.authTokenService = authTokenService;
        this.applicationConfig = applicationConfig;
        this.ucUri = ucUri;
    }

    public URI authorize(String idpId, HttpServletRequest request) {
        FederationOidcIdp idp = idpRepository.findActive(requireInstId(), idpId)
                .orElseThrow(() -> notFound(idpId));
        String state = randomToken();
        String nonce = randomToken();
        String codeVerifier = randomToken();
        String redirectUri = WebContext.getContextPath(request, false) + ApiVersion.PREFIX
                + "/sign/federation/oidc/" + idp.id() + "/callback";
        stateStore.save(state, new FederationOidcPending(
                idp.id(), idp.instId(), nonce, codeVerifier, redirectUri));
        String authorizationUrl = UriComponentsBuilder.fromUriString(
                        idp.authorizationEndpoint())
                .queryParam("response_type", "code")
                .queryParam("client_id", idp.clientId())
                .queryParam("redirect_uri", redirectUri)
                .queryParam("scope", idp.scopes())
                .queryParam("state", state)
                .queryParam("nonce", nonce)
                .queryParam("code_challenge", pkceChallenge(codeVerifier))
                .queryParam("code_challenge_method", "S256")
                .build()
                .encode()
                .toUriString();
        return URI.create(authorizationUrl);
    }

    public URI callback(String idpId, String code, String state, String error,
                        HttpServletRequest request) {
        if (StringUtils.isBlank(state)) {
            throw invalidState();
        }
        FederationOidcPending pending = stateStore.consume(state).orElseThrow(
                FederationOidcService::invalidState);
        if (!pending.idpId().equals(idpId)) {
            throw invalidState();
        }
        if (StringUtils.isNotBlank(error)) {
            throw new ValidationException("OIDC_FEDERATION_REJECTED",
                    "The upstream identity provider rejected the sign-in");
        }
        if (StringUtils.isBlank(code)) {
            throw new ValidationException("OIDC_CODE_MISSING",
                    "The upstream identity provider returned no authorization code");
        }
        FederationOidcIdp idp = idpRepository.findActive(pending.instId(), idpId)
                .orElseThrow(() -> notFound(idpId));
        FederationOidcClient.TokenResponse tokens =
                client.exchangeCode(idp, code, pending.redirectUri());
        Map<String, Object> claims = new LinkedHashMap<>(idTokenVerifier.verify(
                idp, tokens.idToken(), pending.nonce(), client.fetchJwks(idp.jwksUri())));
        if (StringUtils.isNotBlank(idp.userinfoEndpoint())) {
            Map<String, Object> profile = client.fetchUserInfo(idp, tokens.accessToken());
            Object subject = profile.get("sub");
            if (subject != null && !subject.equals(claims.get("sub"))) {
                throw new ValidationException("OIDC_USERINFO_INVALID",
                        "The upstream user profile does not match the identity token");
            }
            claims.putAll(profile);
        }
        UserInfo user = provisioner.resolve(idp, claims);
        loginCompletionService.enforceRisk(user);
        LoginCredential credential = new LoginCredential(user.getUsername(), "",
                AbstractAuthenticationProvider.AuthType.TRUSTED);
        // The upstream provider cannot complete a BrainID second factor, so the sign-in flow must ask for it.
        credential.setRequireMfa(true);
        Authentication authentication = authenticationProvider.createOnlineTicket(
                credential, user);
        loginCompletionService.recordLogin(user, authentication, ConstsLoginType.JWT,
                "oidc_federation");
        String target = StringUtils.isNotBlank(ucUri)
                ? ucUri : WebContext.getContextPath(request, false);
        if (authentication.getPrincipal() instanceof SignPrincipal principal
                && principal.getTwoFactor() > 0) {
            return URI.create(stepUpUrl(authentication, principal.getTwoFactor(), target));
        }
        return URI.create(target);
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

    private static String requireInstId() {
        Institutions institution = WebContext.getInst();
        String instId = institution == null ? null : institution.getId();
        if (StringUtils.isBlank(instId)) {
            throw new NotFoundException("OIDC_IDP_NOT_FOUND",
                    "The sign-in domain does not resolve to an upstream identity provider");
        }
        return instId;
    }

    private static String randomToken() {
        return Base64.getUrlEncoder().withoutPadding()
                .encodeToString(CryptoFacade.randomBytes(TOKEN_BYTES));
    }

    private static String pkceChallenge(String codeVerifier) {
        byte[] digest = CryptoFacade.digest("SHA-256",
                codeVerifier.getBytes(StandardCharsets.UTF_8));
        return Base64.getUrlEncoder().withoutPadding().encodeToString(digest);
    }

    private static ValidationException invalidState() {
        return new ValidationException("OIDC_STATE_INVALID",
                "The sign-in request has expired; start the sign-in again");
    }

    private static NotFoundException notFound(String idpId) {
        return new NotFoundException("OIDC_IDP_NOT_FOUND",
                "The upstream identity provider was not found: " + idpId);
    }
}