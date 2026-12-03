package cn.tolim.brainid.communal.authentication.social.endpoint;

import cn.tolim.brainid.communal.authentication.core.jwt.AuthTokenService;
import cn.tolim.brainid.communal.authentication.provider.AbstractAuthenticationProvider;
import cn.tolim.brainid.communal.authentication.social.oauth.exception.AuthException;
import cn.tolim.brainid.communal.authentication.social.oauth.model.AuthCallback;
import cn.tolim.brainid.communal.authentication.social.oauth.model.AuthResponse;
import cn.tolim.brainid.communal.authentication.social.oauth.model.AuthUser;
import cn.tolim.brainid.communal.authentication.social.oauth.request.AuthRequest;
import cn.tolim.brainid.communal.authentication.social.service.SocialSignOnProviderService;
import cn.tolim.brainid.communal.authentication.social.service.SocialsAssociateService;
import cn.tolim.brainid.communal.core.config.ApplicationConfig;
import cn.tolim.brainid.communal.data.common.entity.WebContext;
import cn.tolim.brainid.communal.data.social.entity.SocialsAssociate;
import jakarta.servlet.http.HttpServletRequest;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Qualifier;

public abstract class AbstractSocialSignOnEndpoint {
    private static final Logger _logger = LoggerFactory.getLogger(AbstractSocialSignOnEndpoint.class);
    private static final String SESSION_AUTH_REQUEST_PREFIX = "brainid:social:auth-request:";

    protected final SocialSignOnProviderService socialSignOnProviderService;
    protected final SocialsAssociateService socialsAssociateService;
    protected final AbstractAuthenticationProvider authenticationProvider;
    protected final AuthTokenService authTokenService;
    protected final ApplicationConfig applicationConfig;

    protected AbstractSocialSignOnEndpoint(
            SocialSignOnProviderService socialSignOnProviderService,
            SocialsAssociateService socialsAssociateService,
            @Qualifier("authenticationProvider") AbstractAuthenticationProvider authenticationProvider,
            AuthTokenService authTokenService,
            ApplicationConfig applicationConfig) {
        this.socialSignOnProviderService = socialSignOnProviderService;
        this.socialsAssociateService = socialsAssociateService;
        this.authenticationProvider = authenticationProvider;
        this.authTokenService = authTokenService;
        this.applicationConfig = applicationConfig;
    }

    protected AuthRequest buildAuthRequest(String instId, String provider, String baseUrl) {
        AuthRequest authRequest = socialSignOnProviderService.getAuthRequest(instId, provider, baseUrl);
        WebContext.getRequest().getSession().setAttribute(
                SESSION_AUTH_REQUEST_PREFIX + provider.toLowerCase(), authRequest);
        return authRequest;
    }

    protected AuthRequest currentAuthRequest(String instId, String provider, String redirectUri) {
        Object sessionRequest = WebContext.getRequest().getSession().getAttribute(
                SESSION_AUTH_REQUEST_PREFIX + provider.toLowerCase());
        if (sessionRequest instanceof AuthRequest authRequest) {
            return authRequest;
        }
        _logger.debug("Session authRequest is missing, rebuilding provider {}", provider);
        return socialSignOnProviderService.getAuthRequestWithRedirect(instId, provider, redirectUri);
    }

    protected void clearAuthRequest(String provider) {
        WebContext.getRequest().getSession().removeAttribute(
                SESSION_AUTH_REQUEST_PREFIX + provider.toLowerCase());
    }

    protected SocialsAssociate authCallback(String instId, String provider, String redirectUri) {
        HttpServletRequest request = WebContext.getRequest();
        AuthCallback authCallback = AuthCallback.builder()
                .code(request.getParameter("code"))
                .auth_code(request.getParameter("auth_code"))
                .oauth_token(request.getParameter("oauthToken"))
                .authorization_code(request.getParameter("authorization_code"))
                .oauth_verifier(request.getParameter("oauthVerifier"))
                .state(request.getParameter("state"))
                .build();
        _logger.debug("Callback provider {} code {} state {}", provider,
                authCallback.getCode(), authCallback.getState());

        AuthRequest authRequest = currentAuthRequest(instId, provider, redirectUri);
        AuthResponse<?> authResponse = authRequest.login(authCallback);
        if (!authResponse.ok()) {
            throw new AuthException(authResponse.getCode(), authResponse.getMsg());
        }
        if (!(authResponse.getData() instanceof AuthUser authUser)) {
            throw new AuthException("Provider " + provider + " returned no AuthUser");
        }

        SocialsAssociate socialsAssociate = new SocialsAssociate();
        socialsAssociate.setProvider(provider);
        socialsAssociate.setSocialUserId(socialSignOnProviderService.getAccountId(provider, authResponse));
        socialsAssociate.setInstId(instId);
        if (authUser.getRawUserInfo() != null) {
            socialsAssociate.setSocialUserInfo(authUser.getRawUserInfo().toString());
        }
        clearAuthRequest(provider);
        return socialsAssociate;
    }
}
