package cn.tolim.brainid.communal.protocol.oauth20.provider.userinfo.endpoint;

import cn.tolim.brainid.communal.authentication.core.SignPrincipal;
import cn.tolim.brainid.communal.authentication.core.condition.ConditionalOnProtocolEndpoints;
import cn.tolim.brainid.communal.core.constant.web.ContentType;
import cn.tolim.brainid.communal.core.http.HttpResponseAdapter;
import cn.tolim.brainid.communal.core.http.RequestTokenUtils;
import cn.tolim.brainid.communal.core.util.codec.JsonUtils;
import cn.tolim.brainid.communal.core.util.text.StringGenerator;
import cn.tolim.brainid.communal.crypto.jwt.DefaultJwtEncryptionAndDecryptionService;
import cn.tolim.brainid.communal.crypto.jwt.DefaultJwtSigningAndValidationService;
import cn.tolim.brainid.communal.data.action.ActionContext;
import cn.tolim.brainid.communal.data.action.ActionHttpHookService;
import cn.tolim.brainid.communal.data.action.ActionHttpPayload;
import cn.tolim.brainid.communal.data.action.ActionService;
import cn.tolim.brainid.communal.data.apps.entity.Apps;
import cn.tolim.brainid.communal.data.apps.entity.ClientDetails;
import cn.tolim.brainid.communal.data.apps.service.AppsService;
import cn.tolim.brainid.communal.data.common.entity.WebConstants;
import cn.tolim.brainid.communal.data.idm.entity.UserInfo;
import cn.tolim.brainid.communal.data.idm.service.UserInfoService;
import cn.tolim.brainid.communal.data.scope.ScopePermissionService;
import cn.tolim.brainid.communal.protocol.authorize.endpoint.AbstractAuthorizeAdapter;
import cn.tolim.brainid.communal.protocol.oauth20.common.OAuth2Constants;
import cn.tolim.brainid.communal.protocol.oauth20.common.exceptions.OAuth2Exception;
import cn.tolim.brainid.communal.protocol.oauth20.oidc.idtoken.OIDCIdTokenEnhancer;
import cn.tolim.brainid.communal.protocol.oauth20.provider.ClientDetailsService;
import cn.tolim.brainid.communal.protocol.oauth20.provider.OAuth2Authentication;
import cn.tolim.brainid.communal.protocol.oauth20.provider.token.DefaultTokenServices;
import com.nimbusds.jose.*;
import com.nimbusds.jwt.JWTClaimsSet;
import com.nimbusds.jwt.JWTClaimsSet.Builder;
import com.nimbusds.jwt.SignedJWT;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.apache.commons.lang3.StringUtils;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Controller;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestMethod;
import org.springframework.web.bind.annotation.ResponseBody;

import java.security.NoSuchAlgorithmException;
import java.security.spec.InvalidKeySpecException;
import java.util.*;

@Tag(name = "OAuth 2.0 认证")
@ConditionalOnProtocolEndpoints
@Controller
public class UserInfoOIDCEndpoint {
    static final Logger _logger = LoggerFactory.getLogger(UserInfoOIDCEndpoint.class);
    @Autowired
    protected AppsService appsService;
    @Autowired
    protected HttpResponseAdapter httpResponseAdapter;
    OAuthDefaultUserInfoAdapter defaultOAuthUserInfoAdapter = new OAuthDefaultUserInfoAdapter();
    @Autowired
    @Qualifier("oauth20JdbcClientDetailsService")
    private ClientDetailsService clientDetailsService;
    @Autowired
    @Qualifier("oauth20TokenServices")
    private DefaultTokenServices oauth20tokenServices;
    @Autowired
    private UserInfoService userInfoService;
    @Autowired
    private ActionService actionService;
    @Autowired
    private ActionHttpHookService actionHttpHookService;
    @Value("${brainid.oauth.scope-permissions.enabled:false}")
    private boolean permissionClaimsEnabled;
    private ScopePermissionService scopePermissionService;

    @Operation(summary = "OIDC 用户信息接口", description = "请求参数access_token , header Authorization , token ", method = "GET")
    @RequestMapping(value = OAuth2Constants.ENDPOINT.ENDPOINT_OPENID_CONNECT_USERINFO, method = {RequestMethod.POST, RequestMethod.GET})
    @ResponseBody
    public String connect10aUserInfo(HttpServletRequest request,
                                     HttpServletResponse response) {
        String access_token = RequestTokenUtils.resolveAccessToken(request);
        if (!StringGenerator.uuidMatches(access_token)) {
            return JsonUtils.toString(accessTokenFormatError(access_token));
        }

        String principal = "";
        OAuth2Authentication oAuth2Authentication = null;
        try {
            oAuth2Authentication = oauth20tokenServices.loadAuthentication(access_token);

            principal = ((SignPrincipal) oAuth2Authentication.getPrincipal()).getUsername();

            Set<String> scopes = oAuth2Authentication.getOAuth2Request().getScope();
            ClientDetails clientDetails =
                    clientDetailsService.loadClientByClientId(oAuth2Authentication.getOAuth2Request().getClientId(), true);

            UserInfo userInfo = queryUserInfo(principal);
            String userJson = "";
            Builder jwtClaimsSetBuilder = new JWTClaimsSet.Builder();

            SignPrincipal oauthPrincipal = (SignPrincipal) oAuth2Authentication.getUserAuthentication().getPrincipal();

            String subject = AbstractAuthorizeAdapter.getValueByUserAttr(userInfo, clientDetails.getSubject());
            _logger.debug("userId : {} , username : {} , displayName : {} , subject : {}",
                    userInfo.getId(),
                    userInfo.getUsername(),
                    userInfo.getDisplayName(),
                    subject);

            jwtClaimsSetBuilder.claim("sub", subject);
            jwtClaimsSetBuilder.claim("institution", userInfo.getInstId());
            jwtClaimsSetBuilder.claim(WebConstants.ONLINE_TICKET_NAME, oauthPrincipal.getSessionId());

            if (scopes.contains("profile")) {
                jwtClaimsSetBuilder.claim("userId", userInfo.getId());
                jwtClaimsSetBuilder.claim("user", userInfo.getUsername());
                jwtClaimsSetBuilder.claim("name", userInfo.getDisplayName());
                jwtClaimsSetBuilder.claim("preferred_username", userInfo.getDisplayName());
                jwtClaimsSetBuilder.claim("given_name", userInfo.getGivenName());
                jwtClaimsSetBuilder.claim("family_name", userInfo.getFamilyName());
                jwtClaimsSetBuilder.claim("middle_name", userInfo.getMiddleName());
                jwtClaimsSetBuilder.claim("nickname", userInfo.getNickName());
                jwtClaimsSetBuilder.claim("profile", "profile");
                jwtClaimsSetBuilder.claim("picture", "picture");
                jwtClaimsSetBuilder.claim("displayName", userInfo.getDisplayName());

                jwtClaimsSetBuilder.claim("departmentId", userInfo.getDepartmentId());
                jwtClaimsSetBuilder.claim("department", userInfo.getDepartment());

                String gender;
                switch (userInfo.getGender()) {
                    case UserInfo.GENDER.MALE:
                        gender = "male";
                        break;
                    case UserInfo.GENDER.FEMALE:
                        gender = "female";
                        break;
                    default:
                        gender = "unknown";
                }
                jwtClaimsSetBuilder.claim("gender", gender);
                jwtClaimsSetBuilder.claim("zoneinfo", userInfo.getTimeZone());
                jwtClaimsSetBuilder.claim("locale", userInfo.getLocale());
                jwtClaimsSetBuilder.claim("updated_time", userInfo.getModifiedDate());
                jwtClaimsSetBuilder.claim("birthdate", userInfo.getBirthDate());
            }

            if (scopes.contains("email")) {
                jwtClaimsSetBuilder.claim("email", userInfo.getWorkEmail());
                jwtClaimsSetBuilder.claim("email_verified", false);
            }

            if (scopes.contains("phone")) {
                jwtClaimsSetBuilder.claim("phone_number", userInfo.getWorkPhoneNumber());
                jwtClaimsSetBuilder.claim("phone_number_verified", false);
            }

            if (scopes.contains("address")) {
                HashMap<String, String> addressFields = new HashMap<String, String>();
                addressFields.put("country", userInfo.getWorkCountry());
                addressFields.put("region", userInfo.getWorkRegion());
                addressFields.put("locality", userInfo.getWorkLocality());
                addressFields.put("street_address", userInfo.getWorkStreetAddress());
                addressFields.put("formatted", userInfo.getWorkAddressFormatted());
                addressFields.put("postal_code", userInfo.getWorkPostalCode());

                jwtClaimsSetBuilder.claim("address", addressFields);
            }

            jwtClaimsSetBuilder
                    .jwtID(UUID.randomUUID().toString())
                    .audience(Arrays.asList(clientDetails.getClientId()))
                    .issueTime(new Date())
                    .expirationTime(new Date(new Date().getTime() + clientDetails.getAccessTokenValiditySeconds() * 1000));

            JWTClaimsSet userInfoJWTClaims = jwtClaimsSetBuilder.build();
            Map<String, String> actionClaims = actionClaims(clientDetails, userInfo, scopes,
                    userInfoJWTClaims);
            if (!actionClaims.isEmpty()) {
                JWTClaimsSet.Builder enriched = new JWTClaimsSet.Builder(userInfoJWTClaims);
                actionClaims.forEach(enriched::claim);
                userInfoJWTClaims = enriched.build();
            }
            // HTTP hooks run before the response is built and fail the response when they fail.
            Map<String, Object> hookClaims = httpClaims(clientDetails, userInfo, scopes,
                    userInfoJWTClaims);
            if (!hookClaims.isEmpty()) {
                JWTClaimsSet.Builder enriched = new JWTClaimsSet.Builder(userInfoJWTClaims);
                hookClaims.forEach(enriched::claim);
                userInfoJWTClaims = enriched.build();
            }
            userInfoJWTClaims = withPermissionClaims(userInfoJWTClaims, clientDetails, scopes);
            userJson = serializeUserInfo(clientDetails, userInfoJWTClaims, response);
            return userJson;

        } catch (OAuth2Exception e) {
            HashMap<String, Object> authzException = new HashMap<String, Object>();
            authzException.put(OAuth2Exception.ERROR, e.getOAuth2ErrorCode());
            authzException.put(OAuth2Exception.DESCRIPTION, e.getMessage());
            return JsonUtils.toString(authzException);
        }
    }

    String serializeUserInfo(ClientDetails clientDetails, JWTClaimsSet userInfoJWTClaims,
                             HttpServletResponse response) {
        if ("NORMAL".equalsIgnoreCase(clientDetails.getUserInfoResponse())) {
            response.setContentType(ContentType.APPLICATION_JSON_UTF8);
            return userInfoJWTClaims.toString();
        }
        boolean encrypt = "ENCRYPTION".equalsIgnoreCase(clientDetails.getUserInfoResponse());
        if (!encrypt && !"SIGNING".equalsIgnoreCase(clientDetails.getUserInfoResponse())) {
            throw new OAuth2Exception("Unsupported userinfo response format.");
        }
        if (StringUtils.isBlank(clientDetails.getSignature())
                || "none".equalsIgnoreCase(clientDetails.getSignature())) {
            throw new OAuth2Exception(
                    "UserInfo JWT signing algorithm must be configured and must not be none.");
        }

        SignedJWT signedJwt;
        try {
            DefaultJwtSigningAndValidationService jwtSignerService =
                    new DefaultJwtSigningAndValidationService(
                            clientDetails.getSignatureKey(),
                            clientDetails.getClientId() + "_sig",
                            clientDetails.getSignature());
            JWTClaimsSet signedClaims = new JWTClaimsSet.Builder(userInfoJWTClaims)
                    .claim("kid", jwtSignerService.getDefaultSignerKeyId())
                    .build();
            signedJwt = new SignedJWT(
                    new JWSHeader(jwtSignerService.getDefaultSigningAlgorithm()), signedClaims);
            jwtSignerService.signJwt(signedJwt);
        } catch (NoSuchAlgorithmException | InvalidKeySpecException | JOSEException
                 | IllegalArgumentException exception) {
            throw new OAuth2Exception("UserInfo JWT signing failed.", exception);
        }
        if (signedJwt.getState() != SignedJWT.State.SIGNED
                || signedJwt.getSignature() == null) {
            throw new OAuth2Exception("UserInfo JWT signing did not produce a signed token.");
        }
        if (!encrypt) {
            response.setContentType(ContentType.APPLICATION_JWT_UTF8);
            return signedJwt.serialize();
        }
        if (StringUtils.isBlank(clientDetails.getAlgorithm())
                || "none".equalsIgnoreCase(clientDetails.getAlgorithm())) {
            throw new OAuth2Exception(
                    "UserInfo JWT encryption algorithm must be configured and must not be none.");
        }

        try {
            DefaultJwtEncryptionAndDecryptionService jwtEncryptionService =
                    new DefaultJwtEncryptionAndDecryptionService(
                            clientDetails.getAlgorithmKey(),
                            clientDetails.getClientId() + "_enc",
                            clientDetails.getAlgorithm());
            JWEHeader jweHeader = new JWEHeader(
                    jwtEncryptionService.getDefaultAlgorithm(clientDetails.getAlgorithm()),
                    jwtEncryptionService.parseEncryptionMethod(clientDetails.getEncryptionMethod()));
            JWEObject jweObject = new JWEObject(
                    new JWEHeader.Builder(jweHeader)
                            .contentType("JWT")
                            .build(),
                    signedJwt.getPayload());
            jwtEncryptionService.encryptJwt(jweObject);
            if (jweObject.getState() != JWEObject.State.ENCRYPTED) {
                throw new OAuth2Exception("UserInfo JWT encryption did not produce an encrypted token.");
            }
            response.setContentType(ContentType.APPLICATION_JWT_UTF8);
            return jweObject.serialize();
        } catch (NoSuchAlgorithmException | InvalidKeySpecException | JOSEException
                 | IllegalArgumentException exception) {
            throw new OAuth2Exception("UserInfo JWT encryption failed.", exception);
        }
    }

    public HashMap<String, Object> accessTokenFormatError(String access_token) {
        HashMap<String, Object> atfe = new HashMap<String, Object>();
        atfe.put(OAuth2Exception.ERROR, "token Format Invalid");
        atfe.put(OAuth2Exception.DESCRIPTION, "access Token Format Invalid");

        return atfe;
    }

    public UserInfo queryUserInfo(String userId) {
        return (UserInfo) userInfoService.findByUsername(userId);
    }

    private Map<String, String> actionClaims(ClientDetails clientDetails, UserInfo userInfo,
                                             Set<String> scopes, JWTClaimsSet claims) {
        String clientId = clientDetails.getClientId();
        Apps app = appsService.get(clientId, true);
        ActionContext context = new ActionContext(
                ActionContext.userAttributes(userInfo),
                ActionContext.applicationAttributes(clientId, app, clientDetails.getProtocol()),
                ActionContext.sessionAttributes(userInfo.getInstId(), clientId, scopes),
                claims.getClaims());
        return actionService.claimValues(userInfo.getInstId(), clientId, context);
    }

    private Map<String, Object> httpClaims(ClientDetails clientDetails, UserInfo userInfo,
                                           Set<String> scopes, JWTClaimsSet claims) {
        String clientId = clientDetails.getClientId();
        ActionHttpPayload payload = ActionHttpPayload.forClient(userInfo, clientId, scopes,
                claims.getClaims());
        return actionHttpHookService.preTokenClaims(userInfo.getInstId(), clientId, payload);
    }

    JWTClaimsSet withPermissionClaims(JWTClaimsSet claims, ClientDetails clientDetails,
                                      Set<String> scopes) {
        Set<String> permissions = permissions(clientDetails, scopes);
        if (permissions.isEmpty()) {
            return claims;
        }
        return new JWTClaimsSet.Builder(claims)
                .claim(OIDCIdTokenEnhancer.PERMISSIONS_CLAIM, permissions)
                .build();
    }

    private Set<String> permissions(ClientDetails clientDetails, Set<String> scopes) {
        if (!permissionClaimsEnabled) {
            return Set.of();
        }
        return scopePermissionService.permissions(clientDetails.getInstId(),
                clientDetails.getClientId(), scopes);
    }

    @Autowired
    public void setScopePermissionService(ScopePermissionService scopePermissionService) {
        this.scopePermissionService = scopePermissionService;
    }

    public void setPermissionClaimsEnabled(boolean permissionClaimsEnabled) {
        this.permissionClaimsEnabled = permissionClaimsEnabled;
    }

    public void setOauth20tokenServices(DefaultTokenServices oauth20tokenServices) {
        this.oauth20tokenServices = oauth20tokenServices;
    }

    public void setUserInfoService(UserInfoService userInfoService) {
        this.userInfoService = userInfoService;
    }
}
