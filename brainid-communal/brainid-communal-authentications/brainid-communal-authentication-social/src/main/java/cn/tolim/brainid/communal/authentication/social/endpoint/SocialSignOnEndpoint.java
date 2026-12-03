package cn.tolim.brainid.communal.authentication.social.endpoint;

import cn.tolim.brainid.communal.authentication.core.LoginCredential;
import cn.tolim.brainid.communal.authentication.core.annotation.CurrentUser;
import cn.tolim.brainid.communal.authentication.core.jwt.AuthJwt;
import cn.tolim.brainid.communal.authentication.core.jwt.AuthTokenService;
import cn.tolim.brainid.communal.authentication.provider.AbstractAuthenticationProvider;
import cn.tolim.brainid.communal.authentication.social.service.SocialSignOnProviderService;
import cn.tolim.brainid.communal.authentication.social.service.SocialsAssociateService;
import cn.tolim.brainid.communal.core.config.ApplicationConfig;
import cn.tolim.brainid.communal.core.constant.auth.ConstsLoginType;
import cn.tolim.brainid.communal.core.id.uuid.UUID;
import cn.tolim.brainid.communal.data.common.entity.Message;
import cn.tolim.brainid.communal.data.common.entity.WebContext;
import cn.tolim.brainid.communal.data.idm.entity.UserInfo;
import cn.tolim.brainid.communal.data.social.entity.SocialsAssociate;
import cn.tolim.brainid.communal.data.social.entity.SocialsProvider;
import jakarta.servlet.http.HttpServletRequest;
import org.apache.commons.lang3.StringUtils;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping(value = "/logon/oauth20")
public class SocialSignOnEndpoint extends AbstractSocialSignOnEndpoint {
    private static final Logger _logger = LoggerFactory.getLogger(SocialSignOnEndpoint.class);

    public SocialSignOnEndpoint(
            SocialSignOnProviderService socialSignOnProviderService,
            SocialsAssociateService socialsAssociateService,
            @Qualifier("authenticationProvider") AbstractAuthenticationProvider authenticationProvider,
            AuthTokenService authTokenService,
            ApplicationConfig applicationConfig) {
        super(socialSignOnProviderService, socialsAssociateService, authenticationProvider,
                authTokenService, applicationConfig);
    }

    @GetMapping("/authorize/{provider}")
    public Message<Object> authorize(HttpServletRequest request, @PathVariable String provider) {
        String instId = WebContext.getInst().getId();
        String originUrl = WebContext.getContextPath(request, false);
        String authorizationUrl = buildAuthRequest(instId, provider,
                originUrl + applicationConfig.getFrontendUri())
                .authorize(authTokenService.genRandomJwt());
        _logger.trace("authorize SocialSignOn {}: {}", provider, authorizationUrl);
        return new Message<>(authorizationUrl);
    }

    @GetMapping("/scanqrcode/{provider}")
    public Message<SocialsProvider> scanQrCode(HttpServletRequest request, @PathVariable String provider) {
        String instId = WebContext.getInst().getId();
        String originUrl = WebContext.getContextPath(request, false);
        var authRequest = buildAuthRequest(instId, provider,
                originUrl + applicationConfig.getFrontendUri());
        String state = UUID.generate().toString();
        authRequest.authorize(state);
        SocialsProvider socialsProvider = new SocialsProvider(
                socialSignOnProviderService.get(instId, provider));
        socialsProvider.setState(state);
        socialsProvider.setRedirectUri(socialSignOnProviderService.getRedirectUri(
                originUrl + applicationConfig.getFrontendUri(), provider));
        return new Message<>(socialsProvider);
    }

    @GetMapping("/bind/{provider}")
    public Message<AuthJwt> bind(
            @PathVariable String provider,
            @CurrentUser UserInfo userInfo,
            HttpServletRequest request) {
        String originUrl = WebContext.getContextPath(request, false);
        SocialsAssociate socialsAssociate = authCallback(userInfo.getInstId(), provider,
                originUrl + applicationConfig.getFrontendUri());
        socialsAssociate.setUserId(userInfo.getId());
        socialsAssociate.setUsername(userInfo.getUsername());
        socialsAssociate.setInstId(userInfo.getInstId());
        socialsAssociateService.associate(socialsAssociate);
        return new Message<>();
    }

    @GetMapping("/callback/{provider}")
    public Message<AuthJwt> callback(@PathVariable String provider, HttpServletRequest request) {
        String originUrl = WebContext.getContextPath(request, false);
        String instId = WebContext.getInst().getId();
        SocialsAssociate socialsAssociate = authCallback(instId, provider,
                originUrl + applicationConfig.getFrontendUri());

        SocialsAssociate mappedAssociate = socialsAssociateService.get(socialsAssociate);
        if (mappedAssociate == null) {
            if (StringUtils.isNotEmpty(socialsAssociate.getSocialUserId())) {
                return new Message<>(Message.PROMPT, socialsAssociate.getSocialUserId());
            }
            return new Message<>(Message.ERROR);
        }

        LoginCredential loginCredential = new LoginCredential(
                mappedAssociate.getUsername(), "", ConstsLoginType.SOCIALSIGNON);
        SocialsProvider socialSignOnProvider = socialSignOnProviderService.get(instId, provider);
        loginCredential.setProvider(socialSignOnProvider.getProviderName());
        Authentication authentication = authenticationProvider.authenticateTrusted(loginCredential);
        mappedAssociate.setSocialUserInfo(socialsAssociate.getSocialUserInfo());
        socialsAssociateService.update(mappedAssociate);
        return new Message<>(authTokenService.genAuthJwt(authentication));
    }
}
