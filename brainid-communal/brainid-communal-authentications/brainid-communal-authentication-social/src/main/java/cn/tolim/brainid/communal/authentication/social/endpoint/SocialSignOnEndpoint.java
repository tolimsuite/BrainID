package cn.tolim.brainid.communal.authentication.social.endpoint;

import cn.tolim.brainid.communal.authentication.core.LoginCredential;
import cn.tolim.brainid.communal.authentication.core.annotation.CurrentUser;
import cn.tolim.brainid.communal.authentication.core.jwt.AuthJwt;
import cn.tolim.brainid.communal.authentication.core.jwt.AuthTokenService;
import cn.tolim.brainid.communal.authentication.provider.AbstractAuthenticationProvider;
import cn.tolim.brainid.communal.authentication.social.service.QrCodeLoginService;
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
import io.swagger.v3.oas.annotations.Operation;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.apache.commons.lang3.StringUtils;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.io.IOException;

@RestController
@RequestMapping(value = "/logon/oauth20")
public class SocialSignOnEndpoint extends AbstractSocialSignOnEndpoint {
    private static final Logger _logger = LoggerFactory.getLogger(SocialSignOnEndpoint.class);

    private final QrCodeLoginService qrCodeLoginService;

    public SocialSignOnEndpoint(
            SocialSignOnProviderService socialSignOnProviderService,
            SocialsAssociateService socialsAssociateService,
            @Qualifier("authenticationProvider") AbstractAuthenticationProvider authenticationProvider,
            AuthTokenService authTokenService,
            ApplicationConfig applicationConfig,
            QrCodeLoginService qrCodeLoginService) {
        super(socialSignOnProviderService, socialsAssociateService, authenticationProvider,
                authTokenService, applicationConfig);
        this.qrCodeLoginService = qrCodeLoginService;
    }

    @Operation(summary = "发起社交登录授权")
    @GetMapping("/authorize/{provider}")
    public Message<Object> authorize(HttpServletRequest request, @PathVariable String provider) {
        String instId = WebContext.getInst().getId();
        String originUrl = WebContext.getContextPath(request, false);
        String authorizationUrl = buildAuthRequest(instId, provider,
                originUrl)
                .authorize(authTokenService.genRandomJwt());
        _logger.trace("authorize SocialSignOn {}: {}", provider, authorizationUrl);
        return new Message<>(authorizationUrl);
    }

    @Operation(summary = "获取社交登录扫码信息")
    @GetMapping("/scanqrcode/{provider}")
    public Message<SocialsProvider> scanQrCode(HttpServletRequest request, @PathVariable String provider) {
        String instId = WebContext.getInst().getId();
        String originUrl = WebContext.getContextPath(request, false);
        var authRequest = buildAuthRequest(instId, provider,
                originUrl);
        String state = UUID.generate().toString();
        authRequest.authorize(state);
        SocialsProvider socialsProvider = new SocialsProvider(
                socialSignOnProviderService.get(instId, provider));
        socialsProvider.setState(state);
        socialsProvider.setRedirectUri(socialSignOnProviderService.getRedirectUri(
                originUrl, provider));
        return new Message<>(socialsProvider);
    }

    @Operation(summary = "绑定社交登录账号")
    @GetMapping("/bind/{provider}")
    public Message<AuthJwt> bind(
            @PathVariable String provider,
            @CurrentUser UserInfo userInfo,
            HttpServletRequest request) {
        String originUrl = WebContext.getContextPath(request, false);
        String redirectUri = socialSignOnProviderService.getRedirectUri(
                originUrl, provider);
        SocialsAssociate socialsAssociate = authCallback(userInfo.getInstId(), provider, redirectUri);
        socialsAssociate.setUserId(userInfo.getId());
        socialsAssociate.setUsername(userInfo.getUsername());
        socialsAssociate.setInstId(userInfo.getInstId());
        socialsAssociateService.associate(socialsAssociate);
        return new Message<>();
    }

    @Operation(summary = "处理社交登录回调")
    @GetMapping("/callback/{provider}")
    public Message<AuthJwt> callback(@PathVariable String provider,
                                     HttpServletRequest request,
                                     HttpServletResponse response) throws IOException {
        String originUrl = WebContext.getContextPath(request, false);
        String instId = WebContext.getInst().getId();
        String state = request.getParameter("state");
        boolean qrCodeLogin = qrCodeLoginService.exists(state);

        String redirectUri = qrCodeLogin
                ? qrCodeLoginService.callbackUrl(originUrl, provider)
                : socialSignOnProviderService.getRedirectUri(
                        originUrl, provider);

        SocialsAssociate socialsAssociate;
        try {
            socialsAssociate = authCallback(instId, provider, redirectUri);
        } catch (RuntimeException exception) {
            if (qrCodeLogin) {
                qrCodeLoginService.fail(state, exception.getMessage());
                response.sendRedirect(originUrl + "/login?qr=unbound");
                return null;
            }
            throw exception;
        }

        SocialsAssociate mappedAssociate = socialsAssociateService.get(socialsAssociate);
        if (mappedAssociate == null) {
            if (qrCodeLogin) {
                qrCodeLoginService.fail(state, "账号未绑定");
                response.sendRedirect(originUrl + "/login?qr=unbound");
                return null;
            }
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

        AuthJwt authJwt = authTokenService.genAuthJwt(authentication);
        if (qrCodeLoginService.complete(state, authJwt)) {
            response.sendRedirect(originUrl + "/login?qr=success");
            return null;
        }
        return new Message<>(authJwt);
    }
}
