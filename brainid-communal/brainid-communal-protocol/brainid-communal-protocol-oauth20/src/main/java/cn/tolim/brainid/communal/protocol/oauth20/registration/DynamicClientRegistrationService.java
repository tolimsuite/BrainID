package cn.tolim.brainid.communal.protocol.oauth20.registration;

import cn.tolim.brainid.communal.authentication.otp.ratelimit.OtpRateLimiter;
import cn.tolim.brainid.communal.core.api.ApiVersion;
import cn.tolim.brainid.communal.core.config.ApplicationConfig;
import cn.tolim.brainid.communal.core.error.ValidationException;
import cn.tolim.brainid.communal.crypto.CryptoFacade;
import cn.tolim.brainid.communal.data.apps.entity.Apps;
import cn.tolim.brainid.communal.data.apps.entity.BaseClientDetails;
import cn.tolim.brainid.communal.data.apps.service.AppsService;
import cn.tolim.brainid.communal.protocol.oauth20.common.OAuth2Constants;
import cn.tolim.brainid.communal.protocol.oauth20.provider.ClientRegistrationService;
import com.nimbusds.jose.util.Base64URL;
import org.apache.commons.lang3.StringUtils;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.net.URI;
import java.net.URISyntaxException;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;
import java.util.UUID;

@Service
public class DynamicClientRegistrationService {

    private static final Set<String> DEFAULT_GRANT_TYPES = Set.of(
            OAuth2Constants.PARAMETER.GRANT_TYPE_AUTHORIZATION_CODE,
            OAuth2Constants.PARAMETER.GRANT_TYPE_REFRESH_TOKEN,
            OAuth2Constants.PARAMETER.GRANT_TYPE_CLIENT_CREDENTIALS,
            OAuth2Constants.PARAMETER.GRANT_TYPE_DEVICE_CODE);

    private static final Set<String> LEGACY_GRANT_TYPES = Set.of(
            OAuth2Constants.PARAMETER.GRANT_TYPE_IMPLICIT,
            OAuth2Constants.PARAMETER.GRANT_TYPE_PASSWORD,
            OAuth2Constants.PARAMETER.GRANT_TYPE_TOKEN_EXCHANGE,
            OAuth2Constants.PARAMETER.GRANT_TYPE_CIBA);

    private static final Set<String> SUPPORTED_RESPONSE_TYPES = Set.of("code", "token", "id_token");

    private static final Set<String> SUPPORTED_AUTH_METHODS = Set.of("client_secret_basic", "client_secret_post");

    private static final String BEARER_PREFIX = "Bearer ";

    private static final String REGISTER_SCOPE = "oauth_dcr_register";

    private static final int REGISTER_LIMIT = 10;

    private static final int REGISTER_WINDOW_SECONDS = 3600;

    private final ClientRegistrationService clientRegistrationService;

    private final AppsService appsService;

    private final ApplicationConfig applicationConfig;

    private final OtpRateLimiter otpRateLimiter;

    private final String initialAccessToken;

    private final String instId;

    private final boolean enabled;

    private final boolean legacyGrantTypesEnabled;

    public DynamicClientRegistrationService(
            @Qualifier("oauth20JdbcClientDetailsService") ClientRegistrationService clientRegistrationService,
            AppsService appsService,
            @Qualifier("applicationConfig") ApplicationConfig applicationConfig,
            OtpRateLimiter otpRateLimiter,
            @Value("${brainid.oauth.dcr.enabled:false}") boolean enabled,
            @Value("${brainid.oauth.dcr.initial-access-token:}") String initialAccessToken,
            @Value("${brainid.oauth.dcr.inst-id:}") String instId,
            @Value("${brainid.oauth.dcr.allow-legacy-grants:false}")
            boolean legacyGrantTypesEnabled) {
        if (enabled && (StringUtils.isBlank(initialAccessToken) || StringUtils.isBlank(instId))) {
            throw new IllegalStateException("brainid.oauth.dcr.initial-access-token and "
                    + "brainid.oauth.dcr.inst-id are required when dynamic client registration is enabled");
        }
        this.clientRegistrationService = clientRegistrationService;
        this.appsService = appsService;
        this.applicationConfig = applicationConfig;
        this.otpRateLimiter = otpRateLimiter;
        this.enabled = enabled;
        this.initialAccessToken = initialAccessToken;
        this.instId = instId;
        this.legacyGrantTypesEnabled = legacyGrantTypesEnabled;
    }

    @Transactional
    public RegistrationViews.Registration register(
            RegistrationViews.Request request, String clientAddress, String authorization) {
        if (!enabled) {
            throw new AccessDeniedException("Dynamic client registration is disabled");
        }
        requireInitialAccessToken(authorization);
        if (!otpRateLimiter.tryAcquire(REGISTER_SCOPE, clientAddress,
                REGISTER_LIMIT, REGISTER_WINDOW_SECONDS)) {
            throw new ValidationException("DCR_RATE_LIMITED",
                    "Too many client registration requests, please try again later");
        }
        validateSizes(request);
        List<String> grantTypes = grantTypes(request.grantTypes());
        List<String> responseTypes = responseTypes(request.responseTypes());
        List<String> redirectUris = redirectUris(request.redirectUris(), grantTypes);
        String authMethod = authMethod(request.tokenEndpointAuthMethod());
        String scope = StringUtils.defaultIfBlank(StringUtils.trimToNull(request.scope()), "openid");

        String clientId = UUID.randomUUID().toString();
        String clientSecret = Base64URL.encode(CryptoFacade.randomBytes(32)).toString();
        String clientName = StringUtils.defaultIfBlank(request.clientName(), clientId);

        Apps app = new Apps();
        app.setId(clientId);
        app.setAppName(clientName);
        app.setLoginUrl(redirectUris.isEmpty() ? applicationConfig.getAuthzUri() : redirectUris.get(0));
        app.setProtocol("oauth20");
        app.setStatus(1);
        app.setVisible(1);
        app.setInstId(instId);
        if (!appsService.insertApp(app)) {
            throw new IllegalStateException("Failed to persist the registered application: " + clientId);
        }

        BaseClientDetails details = new BaseClientDetails();
        details.setClientId(clientId);
        details.setClientSecret(clientSecret);
        details.setScope(new LinkedHashSet<>(List.of(scope.split("\\s+"))));
        details.setAuthorizedGrantTypes(grantTypes);
        details.setRegisteredRedirectUri(new LinkedHashSet<>(redirectUris));
        details.setIssuer(applicationConfig.getAuthzUri());
        details.setSignature("RS256");
        details.setInstId(instId);
        clientRegistrationService.addClientDetails(details);

        RegistrationViews.Response response = new RegistrationViews.Response(
                clientId,
                clientSecret,
                java.time.Instant.now().getEpochSecond(),
                0,
                authMethod,
                grantTypes,
                responseTypes,
                redirectUris,
                clientName,
                scope);
        String location = applicationConfig.getAuthzUri() + ApiVersion.PREFIX
                + OAuth2Constants.ENDPOINT.ENDPOINT_REGISTER + "/" + clientId;
        return new RegistrationViews.Registration(response, location);
    }

    private void requireInitialAccessToken(String authorization) {
        if (StringUtils.isBlank(authorization) || !authorization.startsWith(BEARER_PREFIX)) {
            throw new AccessDeniedException("An initial access token is required");
        }
        String presented = authorization.substring(BEARER_PREFIX.length()).trim();
        if (!CryptoFacade.constantTimeEquals(initialAccessToken, presented)) {
            throw new AccessDeniedException("The initial access token is not valid");
        }
    }

    private static void validateSizes(RegistrationViews.Request request) {
        if (request.redirectUris() != null && request.redirectUris().size() > 20) {
            throw new ValidationException("DCR_REDIRECT_URI_LIMIT",
                    "At most 20 redirect URIs can be registered");
        }
        if (request.grantTypes() != null && request.grantTypes().size() > 10) {
            throw new ValidationException("DCR_GRANT_TYPE_LIMIT",
                    "At most 10 grant types can be registered");
        }
        if (request.clientName() != null && request.clientName().length() > 300) {
            throw new ValidationException("DCR_CLIENT_NAME_INVALID",
                    "The client name exceeds 300 characters");
        }
        if (request.scope() != null && request.scope().length() > 1000) {
            throw new ValidationException("DCR_SCOPE_INVALID",
                    "The scope value exceeds 1000 characters");
        }
    }

    private List<String> grantTypes(List<String> requested) {
        List<String> grantTypes = requested == null || requested.isEmpty()
                ? List.of(OAuth2Constants.PARAMETER.GRANT_TYPE_AUTHORIZATION_CODE,
                OAuth2Constants.PARAMETER.GRANT_TYPE_REFRESH_TOKEN)
                : requested;
        for (String grantType : grantTypes) {
            boolean supported = DEFAULT_GRANT_TYPES.contains(grantType)
                    || (legacyGrantTypesEnabled && LEGACY_GRANT_TYPES.contains(grantType));
            if (!supported) {
                throw new ValidationException("DCR_GRANT_TYPE_UNSUPPORTED",
                        "Unsupported grant type: " + grantType);
            }
        }
        return List.copyOf(grantTypes);
    }

    private static List<String> responseTypes(List<String> requested) {
        List<String> responseTypes = requested == null || requested.isEmpty()
                ? List.of(OAuth2Constants.PARAMETER.CODE)
                : requested;
        for (String responseType : responseTypes) {
            if (!SUPPORTED_RESPONSE_TYPES.contains(responseType)) {
                throw new ValidationException("DCR_RESPONSE_TYPE_UNSUPPORTED",
                        "Unsupported response type: " + responseType);
            }
        }
        return List.copyOf(responseTypes);
    }

    private static List<String> redirectUris(List<String> requested, List<String> grantTypes) {
        List<String> redirectUris = requested == null ? List.of() : requested;
        boolean redirectRequired = grantTypes.contains(OAuth2Constants.PARAMETER.GRANT_TYPE_AUTHORIZATION_CODE)
                || grantTypes.contains(OAuth2Constants.PARAMETER.GRANT_TYPE_IMPLICIT);
        if (redirectRequired && redirectUris.isEmpty()) {
            throw new ValidationException("DCR_REDIRECT_URI_REQUIRED",
                    "At least one redirect URI is required for the requested grant types");
        }
        for (String redirectUri : redirectUris) {
            if (!isAbsoluteHttpUri(redirectUri)) {
                throw new ValidationException("DCR_REDIRECT_URI_INVALID",
                        "The redirect URI is not an absolute HTTP URI: " + redirectUri);
            }
            if (redirectUri.length() > 500) {
                throw new ValidationException("DCR_REDIRECT_URI_INVALID",
                        "The redirect URI exceeds 500 characters");
            }
        }
        return List.copyOf(redirectUris);
    }

    private static String authMethod(String requested) {
        String authMethod = StringUtils.defaultIfBlank(requested, "client_secret_basic");
        if (!SUPPORTED_AUTH_METHODS.contains(authMethod)) {
            throw new ValidationException("DCR_AUTH_METHOD_UNSUPPORTED",
                    "Unsupported token endpoint authentication method: " + authMethod);
        }
        return authMethod;
    }

    private static boolean isAbsoluteHttpUri(String value) {
        try {
            URI uri = new URI(value);
            return ("http".equalsIgnoreCase(uri.getScheme()) || "https".equalsIgnoreCase(uri.getScheme()))
                    && StringUtils.isNotBlank(uri.getHost());
        } catch (URISyntaxException e) {
            return false;
        }
    }
}