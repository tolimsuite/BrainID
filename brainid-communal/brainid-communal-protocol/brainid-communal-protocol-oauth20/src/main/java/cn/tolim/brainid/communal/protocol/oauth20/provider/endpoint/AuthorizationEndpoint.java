package cn.tolim.brainid.communal.protocol.oauth20.provider.endpoint;

import cn.tolim.brainid.communal.authentication.core.annotation.CurrentUser;
import cn.tolim.brainid.communal.authentication.core.condition.ConditionalOnProtocolEndpoints;
import cn.tolim.brainid.communal.authentication.core.web.AuthorizationUtils;
import cn.tolim.brainid.communal.data.apps.entity.Apps;
import cn.tolim.brainid.communal.data.apps.entity.ClientDetails;
import cn.tolim.brainid.communal.data.common.entity.Message;
import cn.tolim.brainid.communal.data.common.entity.WebConstants;
import cn.tolim.brainid.communal.data.common.entity.WebContext;
import cn.tolim.brainid.communal.data.idm.entity.UserInfo;
import cn.tolim.brainid.communal.protocol.oauth20.common.OAuth2AccessToken;
import cn.tolim.brainid.communal.protocol.oauth20.common.OAuth2Constants;
import cn.tolim.brainid.communal.protocol.oauth20.common.exceptions.*;
import cn.tolim.brainid.communal.protocol.oauth20.common.util.OAuth2Utils;
import cn.tolim.brainid.communal.protocol.oauth20.par.AuthorizationParametersResolver;
import cn.tolim.brainid.communal.protocol.oauth20.par.ParService;
import cn.tolim.brainid.communal.protocol.oauth20.provider.*;
import cn.tolim.brainid.communal.protocol.oauth20.provider.approval.DefaultUserApprovalHandler;
import cn.tolim.brainid.communal.protocol.oauth20.provider.approval.UserApprovalHandler;
import cn.tolim.brainid.communal.protocol.oauth20.provider.code.AuthorizationCodeServices;
import cn.tolim.brainid.communal.protocol.oauth20.provider.implicit.ImplicitTokenRequest;
import cn.tolim.brainid.communal.protocol.oauth20.provider.request.DefaultOAuth2RequestValidator;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.security.authentication.InsufficientAuthenticationException;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.AuthenticationException;
import org.springframework.stereotype.Controller;
import org.springframework.util.StringUtils;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.bind.support.SessionStatus;
import org.springframework.web.servlet.ModelAndView;
import org.springframework.web.util.UriComponents;
import org.springframework.web.util.UriComponentsBuilder;
import org.springframework.web.util.UriTemplate;

import java.io.UnsupportedEncodingException;
import java.net.URI;
import java.net.URLDecoder;
import java.net.URLEncoder;
import java.security.Principal;
import java.nio.charset.StandardCharsets;
import java.util.*;

@Tag(name = "OAuth 2.0 认证")
@ConditionalOnProtocolEndpoints
@Controller
public class AuthorizationEndpoint extends AbstractEndpoint {
    static final Logger _logger = LoggerFactory.getLogger(AuthorizationEndpoint.class);

    private static final String OAUTH_V20_AUTHORIZATION_URL = "" + OAuth2Constants.ENDPOINT.ENDPOINT_AUTHORIZE + "?client_id=%s&response_type=code&redirect_uri=%s&approval_prompt=auto";

    private RedirectResolver redirectResolver = new DefaultRedirectResolver();

    private UserApprovalHandler userApprovalHandler = new DefaultUserApprovalHandler();

    private OAuth2RequestValidator oauth2RequestValidator = new DefaultOAuth2RequestValidator();

    private AuthorizationParametersResolver authorizationParametersResolver = parameters -> parameters;

    private ParService parService;

    private String userApprovalPage = "forward:" + OAuth2Constants.ENDPOINT.ENDPOINT_APPROVAL_CONFIRM;

    private Object implicitLock = new Object();

    @Operation(summary = "OAuth 2.0 认证接口", description = "传递参数应用ID，自动完成跳转认证拼接", method = "GET")
    @GetMapping(value = {OAuth2Constants.ENDPOINT.ENDPOINT_BASE + "/{id}"})
    public ModelAndView authorize(
            HttpServletRequest request,
            HttpServletResponse response,
            @PathVariable String id) {
        ClientDetails clientDetails = getClientDetailsService().loadClientByClientId(id, true);
        _logger.debug("clientDetails {}", clientDetails);
        String authorizationUrl = String.format(OAUTH_V20_AUTHORIZATION_URL,
                clientDetails.getClientId(),
                URLEncoder.encode(clientDetails.getRegisteredRedirectUri().toArray()[0].toString(),
                        StandardCharsets.UTF_8));

        _logger.debug("authorizationUrl {}", authorizationUrl);

        return WebContext.redirect(authorizationUrl);
    }

    @Operation(summary = "OAuth 2.0 认证接口", description = "传递参数client_id,response_type,redirect_uri等", method = "GET")
    @GetMapping(value = {
            OAuth2Constants.ENDPOINT.ENDPOINT_AUTHORIZE,
            OAuth2Constants.ENDPOINT.ENDPOINT_TENCENT_IOA_AUTHORIZE
    })
    public ModelAndView authorize(
            Map<String, Object> model,
            @RequestParam Map<String, String> parameters,
            @CurrentUser UserInfo currentUser,
            SessionStatus sessionStatus) {

        Principal principal = (Principal) AuthorizationUtils.getAuthentication();
        Map<String, String> authorizationParameters = authorizationParametersResolver.resolve(parameters);
        AuthorizationRequest authorizationRequest = getOAuth2RequestFactory().createAuthorizationRequest(authorizationParameters);

        Set<String> responseTypes = authorizationRequest.getResponseTypes();

        if (!responseTypes.contains(OAuth2Constants.PARAMETER.TOKEN) && !responseTypes.contains(OAuth2Constants.PARAMETER.CODE)) {
            throw new UnsupportedResponseTypeException("Unsupported response types: " + responseTypes);
        }

        if (authorizationRequest.getClientId() == null) {
            throw new InvalidClientException("A client id must be provided");
        }

        try {

            if (!(principal instanceof Authentication) || !((Authentication) principal).isAuthenticated()) {
                throw new InsufficientAuthenticationException(
                        "User must be authenticated with Spring Security before authorization can be completed.");
            }

            ClientDetails client = getClientDetailsService().loadClientByClientId(authorizationRequest.getClientId(), true);

            String redirectUriParameter = authorizationRequest.getRequestParameters()
                    .get(OAuth2Constants.PARAMETER.REDIRECT_URI);
            if (StringUtils.hasText(redirectUriParameter)) {
                redirectUriParameter = URLDecoder.decode(
                        redirectUriParameter, StandardCharsets.UTF_8);
            }
            String resolvedRedirect = redirectResolver.resolveRedirect(redirectUriParameter, client);
            if (!StringUtils.hasText(resolvedRedirect)) {
                throw new RedirectMismatchException(
                        "A redirectUri must be either supplied or preconfigured in the ClientDetails");
            }
            authorizationRequest.setRedirectUri(resolvedRedirect);

            oauth2RequestValidator.validateScope(authorizationRequest, client);
            if (!applicationAccessGuard.isAllowed(client.getClientId())) {
                return WebContext.redirect(getAccessDeniedRedirect(authorizationRequest, responseTypes));
            }
            consumePushedRequest(parameters);

            authorizationRequest = userApprovalHandler.checkForPreApproval(authorizationRequest,
                    (Authentication) principal);
            boolean approved = userApprovalHandler.isApproved(authorizationRequest, (Authentication) principal);
            authorizationRequest.setApproved(approved);

            if (authorizationRequest.isApproved()) {
                if (responseTypes.contains(OAuth2Constants.PARAMETER.TOKEN)) {
                    return new ModelAndView(getImplicitGrantResponse(authorizationRequest));
                }
                if (responseTypes.contains(OAuth2Constants.PARAMETER.CODE)) {
                    return new ModelAndView(getAuthorizationCodeResponse(authorizationRequest,
                            (Authentication) principal));
                }
            }
            Apps app = (Apps) WebContext.getAttribute(WebConstants.AUTHORIZE_SIGN_ON_APP);
            // Reload the cached app when the session is missing it or holds a different id.
            if (app == null || !app.getId().equalsIgnoreCase(authorizationRequest.getClientId())) {
                app = appsService.get(authorizationRequest.getClientId());
                WebContext.setAttribute(WebConstants.AUTHORIZE_SIGN_ON_APP, app);
            }

            momentaryService.put(currentUser.getSessionId(), "authorizationRequest", authorizationRequest);

            return getUserApprovalPageResponse(model, authorizationRequest, (Authentication) principal);

        } catch (RuntimeException e) {
            sessionStatus.setComplete();
            throw e;
        }

    }

    @Operation(summary = "提交 OAuth 2.0 授权确认", description = "根据用户授权结果批准或拒绝授权请求", method = "POST")
    @PostMapping(value = {OAuth2Constants.ENDPOINT.ENDPOINT_AUTHORIZE + "/approval"}, params = OAuth2Constants.PARAMETER.USER_OAUTH_APPROVAL)
    @ResponseBody
    public Message<String> authorizeApproveOrDeny(@RequestParam Map<String, String> approvalParameters, @CurrentUser UserInfo currentUser) {
        Principal principal = (Principal) AuthorizationUtils.getAuthentication();
        if (!(principal instanceof Authentication)) {
            throw new InsufficientAuthenticationException(
                    "User must be authenticated with Spring Security before authorizing an access token.");
        }

        AuthorizationRequest authorizationRequest = (AuthorizationRequest) momentaryService.get(currentUser.getSessionId(), "authorizationRequest");

        if (authorizationRequest == null) {
            throw new InvalidRequestException("Cannot approve uninitialized authorization request.");
        }

        Set<String> responseTypes = authorizationRequest.getResponseTypes();

        if (!applicationAccessGuard.isAllowed(authorizationRequest.getClientId())) {
            if (authorizationRequest.getRedirectUri() == null) {
                throw new InvalidRequestException("Cannot deny request when no redirect URI is provided.");
            }
            return new Message<>(Message.FAIL,
                    getAccessDeniedRedirect(authorizationRequest, responseTypes));
        }

        authorizationRequest.setApprovalParameters(approvalParameters);
        authorizationRequest = userApprovalHandler.updateAfterApproval(authorizationRequest, (Authentication) principal);
        boolean approved = userApprovalHandler.isApproved(authorizationRequest, (Authentication) principal);
        authorizationRequest.setApproved(approved);

        if (authorizationRequest.getRedirectUri() == null) {
            throw new InvalidRequestException("Cannot approve request when no redirect URI is provided.");
        }

        if (!authorizationRequest.isApproved()) {
            return new Message<>(Message.FAIL,
                    getUnsuccessfulRedirect(
                            authorizationRequest,
                            new UserDeniedAuthorizationException("User denied access"),
                            responseTypes.contains(OAuth2Constants.PARAMETER.TOKEN)
                    )
            );
        }

        if (responseTypes.contains(OAuth2Constants.PARAMETER.TOKEN)) {
            return new Message<>(getImplicitGrantResponse(authorizationRequest));
        }

        return new Message<>(getAuthorizationCodeResponse(authorizationRequest, (Authentication) principal));
    }

    private String getAccessDeniedRedirect(AuthorizationRequest authorizationRequest,
                                           Set<String> responseTypes) {
        return getUnsuccessfulRedirect(
                authorizationRequest,
                new UserDeniedAuthorizationException("Application access denied"),
                responseTypes.contains(OAuth2Constants.PARAMETER.TOKEN));
    }

    private void consumePushedRequest(Map<String, String> parameters) {
        String requestUri = parameters.get(OAuth2Constants.PARAMETER.REQUEST_URI);
        // The pushed request is single use, but only once the authenticated request is accepted.
        if (StringUtils.hasText(requestUri)) {
            parService.markConsumed(requestUri);
        }
    }

    private ModelAndView getUserApprovalPageResponse(Map<String, Object> model,
                                                     AuthorizationRequest authorizationRequest, Authentication principal) {
        logger.debug("Loading user approval page: " + userApprovalPage);
        model.putAll(userApprovalHandler.getUserApprovalRequest(authorizationRequest, principal));
        return new ModelAndView(userApprovalPage, model);
    }

    private String getImplicitGrantResponse(AuthorizationRequest authorizationRequest) {
        try {
            TokenRequest tokenRequest = getOAuth2RequestFactory().createTokenRequest(authorizationRequest, "implicit");
            OAuth2Request storedOAuth2Request = getOAuth2RequestFactory().createOAuth2Request(authorizationRequest);

            OAuth2AccessToken accessToken = getAccessTokenForImplicitGrant(tokenRequest, storedOAuth2Request);
            if (accessToken == null) {
                throw new UnsupportedResponseTypeException("Unsupported response type: token");
            }
            return appendAccessToken(authorizationRequest, accessToken);
        } catch (OAuth2Exception e) {
            return getUnsuccessfulRedirect(authorizationRequest, e, true);
        }
    }

    private OAuth2AccessToken getAccessTokenForImplicitGrant(TokenRequest tokenRequest,
                                                             OAuth2Request storedOAuth2Request) {
        OAuth2AccessToken accessToken = null;
        synchronized (this.implicitLock) {
            accessToken = getTokenGranter().grant("implicit", new ImplicitTokenRequest(tokenRequest, storedOAuth2Request));
        }
        return accessToken;
    }

    private String getAuthorizationCodeResponse(AuthorizationRequest authorizationRequest, Authentication authUser) {
        try {
            String successfulRedirect = getSuccessfulRedirect(
                    authorizationRequest,
                    generateCode(authorizationRequest, authUser)
            );
            _logger.debug("successfulRedirect {}", successfulRedirect);
            return successfulRedirect;
        } catch (OAuth2Exception e) {
            return getUnsuccessfulRedirect(authorizationRequest, e, false);
        }
    }

    private String appendAccessToken(AuthorizationRequest authorizationRequest, OAuth2AccessToken accessToken) {

        Map<String, Object> vars = new HashMap<String, Object>();

        String requestedRedirect = authorizationRequest.getRedirectUri();
        if (accessToken == null) {
            throw new InvalidRequestException("An implicit grant could not be made");
        }
        StringBuilder url = new StringBuilder(requestedRedirect);
        if (requestedRedirect.contains("#")) {
            url.append("&");
        } else {
            url.append("#");
        }

        url.append(templateUrlVar(OAuth2Constants.PARAMETER.ACCESS_TOKEN));
        url.append("&").append(templateUrlVar(OAuth2Constants.PARAMETER.TOKEN_TYPE));
        vars.put(OAuth2Constants.PARAMETER.ACCESS_TOKEN, accessToken.getValue());
        vars.put(OAuth2Constants.PARAMETER.TOKEN_TYPE, accessToken.getTokenType());
        String state = authorizationRequest.getState();

        if (state != null) {
            url.append("&").append(templateUrlVar(OAuth2Constants.PARAMETER.STATE));
            vars.put(OAuth2Constants.PARAMETER.STATE, state);
        }
        Date expiration = accessToken.getExpiration();
        if (expiration != null) {
            long expires_in = (expiration.getTime() - System.currentTimeMillis()) / 1000;
            url.append("&").append(templateUrlVar(OAuth2Constants.PARAMETER.EXPIRES_IN));
            vars.put(OAuth2Constants.PARAMETER.EXPIRES_IN, expires_in);
        }
        String originalScope = authorizationRequest.getRequestParameters().get(OAuth2Constants.PARAMETER.SCOPE);
        if (originalScope == null || !OAuth2Utils.parseParameterList(originalScope).equals(accessToken.getScope())) {
            url.append("&").append(templateUrlVar(OAuth2Constants.PARAMETER.SCOPE));
            vars.put(OAuth2Constants.PARAMETER.SCOPE, OAuth2Utils.formatParameterList(accessToken.getScope()));
        }
        Map<String, Object> additionalInformation = accessToken.getAdditionalInformation();
        for (String key : additionalInformation.keySet()) {
            Object value = additionalInformation.get(key);
            if (value != null) {
                url.append("&" + key + "={extra_" + key + "}");
                vars.put("extra_" + key, value);
            }
        }
        UriTemplate template = new UriTemplate(url.toString());
        return template.expand(vars).toString();
    }

    public String templateUrlVar(String parameterName) {
        return parameterName + "={" + parameterName + "}";
    }

    private String generateCode(AuthorizationRequest authorizationRequest, Authentication authentication)
            throws AuthenticationException {

        try {

            OAuth2Request storedOAuth2Request = getOAuth2RequestFactory().createOAuth2Request(authorizationRequest);

            OAuth2Authentication combinedAuth = new OAuth2Authentication(storedOAuth2Request, authentication);
            String code = authorizationCodeServices.createAuthorizationCode(combinedAuth);

            return code;

        } catch (OAuth2Exception e) {

            if (authorizationRequest.getState() != null) {
                e.addAdditionalInformation(OAuth2Constants.PARAMETER.STATE, authorizationRequest.getState());
            }

            throw e;

        }
    }

    private String getSuccessfulRedirect(AuthorizationRequest authorizationRequest, String authorizationCode) {

        if (authorizationCode == null) {
            throw new IllegalStateException("No authorization code found in the current request scope.");
        }

        Map<String, String> query = new LinkedHashMap<String, String>();
        query.put(OAuth2Constants.PARAMETER.CODE, authorizationCode);

        String state = authorizationRequest.getState();
        if (state != null) {
            query.put(OAuth2Constants.PARAMETER.STATE, state);
        }

        String service = authorizationRequest.getRequestParameters().get("service");
        if (service != null) {
            query.put("service", service);
        }

        return append(authorizationRequest.getRedirectUri(), query, false);
    }

    private String getUnsuccessfulRedirect(AuthorizationRequest authorizationRequest, OAuth2Exception failure,
                                           boolean fragment) {

        if (authorizationRequest == null || authorizationRequest.getRedirectUri() == null) {
            throw new UnapprovedClientAuthenticationException("Authorization failure, and no redirect URI.", failure);
        }

        Map<String, String> query = new LinkedHashMap<String, String>();

        query.put("error", failure.getOAuth2ErrorCode());
        query.put("error_description", failure.getMessage());

        if (authorizationRequest.getState() != null) {
            query.put(OAuth2Constants.PARAMETER.STATE, authorizationRequest.getState());
        }

        if (failure.getAdditionalInformation() != null) {
            for (Map.Entry<String, String> additionalInfo : failure.getAdditionalInformation().entrySet()) {
                query.put(additionalInfo.getKey(), additionalInfo.getValue());
            }
        }

        return append(authorizationRequest.getRedirectUri(), query, fragment);

    }

    private String append(String base, Map<String, ?> query, boolean fragment) {
        return append(base, query, null, fragment);
    }

    private String append(String base, Map<String, ?> query, Map<String, String> keys, boolean fragment) {

        UriComponentsBuilder template = UriComponentsBuilder.newInstance();
        UriComponentsBuilder builder = UriComponentsBuilder.fromUriString(base);
        URI redirectUri;
        try {
            redirectUri = builder.build(true).toUri();
        } catch (Exception e) {
            redirectUri = builder.build().toUri();
            builder = UriComponentsBuilder.fromUri(redirectUri);
        }
        template.scheme(redirectUri.getScheme()).port(redirectUri.getPort()).host(redirectUri.getHost())
                .userInfo(redirectUri.getUserInfo()).path(redirectUri.getPath());
        if (fragment || StringUtils.hasLength(redirectUri.getFragment())) {
            StringBuilder values = new StringBuilder();
            if (redirectUri.getFragment() != null) {
                String append = redirectUri.getFragment();
                values.append(append);
            }
            for (String key : query.keySet()) {
                if (values.length() > 0) {
                    if (values.indexOf("?") == -1) {
                        values.append("?");
                    } else {
                        values.append("&");
                    }
                }
                String name = key;
                if (keys != null && keys.containsKey(key)) {
                    name = keys.get(key);
                }
                values.append(name + "={" + key + "}");
            }
            if (values.length() > 0) {
                template.fragment(values.toString());
            }
            UriComponents encoded = template.build().expand(query).encode();
            builder.fragment(encoded.getFragment());
        } else {
            for (String key : query.keySet()) {
                String name = key;
                if (keys != null && keys.containsKey(key)) {
                    name = keys.get(key);
                }
                template.queryParam(name, "{" + key + "}");
            }
            template.fragment(redirectUri.getFragment());
            UriComponents encoded = template.build().expand(query).encode();
            builder.query(encoded.getQuery());
        }

        return builder.build().toUriString();

    }

    public void setUserApprovalPage(String userApprovalPage) {
        this.userApprovalPage = userApprovalPage;
    }

    public void setAuthorizationCodeServices(AuthorizationCodeServices authorizationCodeServices) {
        this.authorizationCodeServices = authorizationCodeServices;
    }

    public void setRedirectResolver(RedirectResolver redirectResolver) {
        this.redirectResolver = redirectResolver;
    }

    public void setUserApprovalHandler(UserApprovalHandler userApprovalHandler) {
        this.userApprovalHandler = userApprovalHandler;
    }

    public void setOAuth2RequestValidator(OAuth2RequestValidator oauth2RequestValidator) {
        this.oauth2RequestValidator = oauth2RequestValidator;
    }

    @Autowired
    public void setAuthorizationParametersResolver(AuthorizationParametersResolver authorizationParametersResolver) {
        this.authorizationParametersResolver = authorizationParametersResolver;
    }

    @Autowired
    public void setParService(ParService parService) {
        this.parService = parService;
    }

}
