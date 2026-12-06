package cn.tolim.brainid.sso.uc;

import cn.tolim.brainid.communal.authentication.core.annotation.CurrentUser;
import cn.tolim.brainid.communal.authentication.core.jwt.AuthTokenService;
import cn.tolim.brainid.communal.authentication.provider.AbstractAuthenticationProvider;
import cn.tolim.brainid.communal.authentication.social.endpoint.AbstractSocialSignOnEndpoint;
import cn.tolim.brainid.communal.authentication.social.oauth.request.AuthRequest;
import cn.tolim.brainid.communal.authentication.social.service.SocialSignOnProviderService;
import cn.tolim.brainid.communal.authentication.social.service.SocialsAssociateService;
import cn.tolim.brainid.communal.core.api.ApiVersion;
import cn.tolim.brainid.communal.core.config.ApplicationConfig;
import cn.tolim.brainid.communal.core.error.NotFoundException;
import cn.tolim.brainid.communal.data.common.entity.WebContext;
import cn.tolim.brainid.communal.data.idm.entity.UserInfo;
import cn.tolim.brainid.communal.data.social.entity.SocialsAssociate;
import cn.tolim.brainid.communal.data.social.entity.SocialsProvider;
import cn.tolim.brainid.communal.data.social.entity.SocialsProviderLogin;
import cn.tolim.brainid.communal.data.social.service.SocialsAssociatesService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.io.IOException;
import java.util.List;
import java.util.Locale;

@Tag(name = "UC个人中心")
@RestController
@RequestMapping(ApiVersion.PREFIX + "/uc/socials")
public class UcSocialController extends AbstractSocialSignOnEndpoint {

    private static final String SESSION_AUTH_REQUEST_PREFIX = "brainid:social:auth-request:";

    private final SocialsAssociatesService socialsAssociatesService;
    private final String ucUri;

    public UcSocialController(
            SocialSignOnProviderService socialSignOnProviderService,
            SocialsAssociateService socialsAssociateService,
            @Qualifier("authenticationProvider") AbstractAuthenticationProvider authenticationProvider,
            AuthTokenService authTokenService,
            ApplicationConfig applicationConfig,
            SocialsAssociatesService socialsAssociatesService,
            @Value("${brainid.server.uc.uri:}") String ucUri) {
        super(socialSignOnProviderService, socialsAssociateService,
                authenticationProvider, authTokenService, applicationConfig);
        this.socialsAssociatesService = socialsAssociatesService;
        this.ucUri = ucUri;
    }

    @Operation(summary = "社交绑定列表", operationId = "ucSocialList")
    @GetMapping
    public UcViews.Socials socials(@CurrentUser UserInfo currentUser) {
        SocialsProviderLogin socials =
                socialSignOnProviderService.loadSocials(currentUser.getInstId());
        List<String> providers = socials.getProviders().stream()
                .map(SocialsProvider::getProvider)
                .distinct()
                .toList();
        List<UcViews.SocialBinding> bindings =
                socialsAssociatesService.queryByUser(currentUser).stream()
                        .map(associate -> new UcViews.SocialBinding(
                                associate.getId(),
                                associate.getProvider(),
                                associate.getSocialUserId()))
                        .toList();
        return new UcViews.Socials(providers, bindings);
    }

    @Operation(summary = "发起社交绑定", operationId = "ucSocialAuthorize")
    @PostMapping("/{provider}/authorize")
    public UcViews.SocialAuthorize authorize(@PathVariable String provider,
                                             HttpServletRequest request,
                                             @CurrentUser UserInfo currentUser) {
        String baseUrl = WebContext.getContextPath(request, false);
        String redirectUri = baseUrl + ApiVersion.PREFIX
                + "/uc/socials/" + provider + "/callback";
        AuthRequest authRequest = socialSignOnProviderService.getAuthRequestWithRedirect(
                currentUser.getInstId(), provider, redirectUri);
        request.getSession().setAttribute(
                SESSION_AUTH_REQUEST_PREFIX + provider.toLowerCase(Locale.ROOT),
                authRequest);
        String state = authTokenService.genRandomJwt();
        return new UcViews.SocialAuthorize(authRequest.authorize(state));
    }

    @Operation(summary = "社交绑定回调", operationId = "ucSocialCallback")
    @GetMapping("/{provider}/callback")
    public void callback(@PathVariable String provider,
                         HttpServletRequest request,
                         HttpServletResponse response,
                         @CurrentUser UserInfo currentUser) throws IOException {
        String baseUrl = WebContext.getContextPath(request, false);
        String redirectUri = baseUrl + ApiVersion.PREFIX
                + "/uc/socials/" + provider + "/callback";
        SocialsAssociate associate = authCallback(
                currentUser.getInstId(), provider, redirectUri);
        associate.setUserId(currentUser.getId());
        associate.setUsername(currentUser.getUsername());
        associate.setInstId(currentUser.getInstId());
        socialsAssociateService.associate(associate);
        String target = ucUri.isBlank() ? baseUrl : ucUri;
        response.sendRedirect(target + "/socials?social=bound");
    }

    @Operation(summary = "解除社交绑定", operationId = "ucSocialDelete")
    @DeleteMapping("/{id}")
    public ResponseEntity<Void> delete(@PathVariable String id,
                                       @CurrentUser UserInfo currentUser) {
        SocialsAssociate associate = socialsAssociatesService.get(id);
        if (associate == null
                || !currentUser.getId().equals(associate.getUserId())) {
            throw new NotFoundException("SOCIAL_BINDING_NOT_FOUND",
                    "Social binding was not found: " + id);
        }
        if (!socialsAssociatesService.delete(id)) {
            throw new IllegalStateException(
                    "Social binding could not be deleted: " + id);
        }
        return ResponseEntity.noContent().build();
    }
}