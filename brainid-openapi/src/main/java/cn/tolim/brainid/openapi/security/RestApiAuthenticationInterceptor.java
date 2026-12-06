package cn.tolim.brainid.openapi.security;

import cn.tolim.brainid.communal.authentication.core.SignPrincipal;
import cn.tolim.brainid.communal.authentication.core.web.AuthorizationUtils;
import cn.tolim.brainid.communal.data.apps.entity.Apps;
import cn.tolim.brainid.communal.data.apps.service.AppsService;
import cn.tolim.brainid.communal.data.authz.access.ApplicationAccessService;
import cn.tolim.brainid.communal.data.risk.QuotaService;
import cn.tolim.brainid.communal.data.risk.RiskProblemWriter;
import cn.tolim.brainid.communal.identity.scim.OpenApiTenant;
import cn.tolim.brainid.communal.security.pat.PersonalAccessTokenAuthenticationFilter;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Component;
import org.springframework.web.servlet.HandlerInterceptor;

import java.io.IOException;
import java.util.List;
import java.util.Locale;
import java.util.Optional;
import java.util.Set;

@Component
public class RestApiAuthenticationInterceptor implements HandlerInterceptor {

    private static final Logger LOGGER =
            LoggerFactory.getLogger(RestApiAuthenticationInterceptor.class);
    private static final String AUTHORIZATION_HEADER = "Authorization";
    private static final String APPLICATION_HEADER = "X-BrainID-App-Id";
    private static final String APPLICATION_ID_ATTRIBUTE =
            "cn.tolim.brainid.openapi.application";
    private static final String OPENAPI_REQUEST_QUOTA = "openapi.requests";
    private static final String PAT_SCOPE_OPENAPI = "openapi";
    private static final String PAT_SCOPE_READ = "openapi:read";
    private static final String PAT_SCOPE_WRITE = "openapi:write";
    private static final Set<String> READ_METHODS = Set.of("GET", "HEAD");

    private final ApplicationCredentialAuthenticator authenticator;
    private final AppsService appsService;
    private final ApplicationAccessService applicationAccessService;
    private final QuotaService quotaService;

    public RestApiAuthenticationInterceptor(ApplicationCredentialAuthenticator authenticator,
                                            AppsService appsService,
                                            ApplicationAccessService applicationAccessService,
                                            QuotaService quotaService) {
        this.authenticator = authenticator;
        this.appsService = appsService;
        this.applicationAccessService = applicationAccessService;
        this.quotaService = quotaService;
    }

    @Override
    public boolean preHandle(HttpServletRequest request,
                             HttpServletResponse response,
                             Object handler) throws Exception {
        if (PersonalAccessTokenAuthenticationFilter.isAuthenticated(request)) {
            return authenticatePersonalToken(request, response);
        }
        Optional<Apps> authenticated =
                authenticator.authenticate(request.getHeader(AUTHORIZATION_HEADER));
        if (authenticated.isEmpty()) {
            LOGGER.info("Rejected Open API request {} {}: invalid application credential",
                    request.getMethod(), request.getRequestURI());
            response.sendError(HttpServletResponse.SC_UNAUTHORIZED,
                    "Invalid application credential");
            return false;
        }
        establish(request, authenticated.get());
        return true;
    }

    private boolean authenticatePersonalToken(HttpServletRequest request,
                                              HttpServletResponse response) throws IOException {
        SignPrincipal principal = AuthorizationUtils.getPrincipal();
        if (principal == null) {
            reject(request, response, HttpStatus.UNAUTHORIZED, "UNAUTHORIZED",
                    "The personal access token identity is not established");
            return false;
        }
        boolean read = READ_METHODS.contains(request.getMethod().toUpperCase(Locale.ROOT));
        String requiredScope = read ? PAT_SCOPE_READ : PAT_SCOPE_WRITE;
        if (!hasOpenApiScope(request, requiredScope)) {
            reject(request, response, HttpStatus.FORBIDDEN, "PAT_SCOPE_REQUIRED",
                    "The personal access token lacks the required scope: " + requiredScope);
            return false;
        }
        String appId = request.getHeader(APPLICATION_HEADER);
        if (appId == null || appId.isBlank()) {
            reject(request, response, HttpStatus.BAD_REQUEST, "PAT_APP_REQUIRED",
                    "The " + APPLICATION_HEADER
                            + " header is required for personal access token requests");
            return false;
        }
        appId = appId.trim();
        Apps application = appsService.get(appId, true);
        if (application == null || !principal.getInstId().equals(application.getInstId())) {
            reject(request, response, HttpStatus.NOT_FOUND, "PAT_APP_NOT_FOUND",
                    "Application was not found: " + appId);
            return false;
        }
        // A personal token proves the user, so the application must still grant that user access.
        if (!applicationAccessService.check(principal.getInstId(), application.getId(),
                principal.getUserId(), principal.isRoleAdministrators()).allowed()) {
            reject(request, response, HttpStatus.FORBIDDEN, "PAT_ACCESS_DENIED",
                    "The user is not allowed to access the application: " + appId);
            return false;
        }
        if (!grantsRight(application.getOpenapiRight(), read)) {
            reject(request, response, HttpStatus.FORBIDDEN, "PAT_APP_RIGHT_REQUIRED",
                    "The application does not allow " + (read ? "read" : "write")
                            + " Open API access");
            return false;
        }
        establish(request, application);
        return true;
    }

    private static boolean hasOpenApiScope(HttpServletRequest request, String requiredScope) {
        Object value = request.getAttribute(
                PersonalAccessTokenAuthenticationFilter.SCOPES_ATTRIBUTE);
        if (!(value instanceof List<?> scopes)) {
            return false;
        }
        return scopes.contains(PAT_SCOPE_OPENAPI) || scopes.contains(requiredScope);
    }

    private static boolean grantsRight(String openapiRight, boolean read) {
        if (openapiRight == null || openapiRight.isBlank()) {
            return false;
        }
        String required = read ? "read" : "write";
        for (String grant : openapiRight.split("[,\\s]+")) {
            if (required.equalsIgnoreCase(grant)) {
                return true;
            }
        }
        return false;
    }

    private void establish(HttpServletRequest request, Apps application) {
        request.setAttribute(APPLICATION_ID_ATTRIBUTE, application.getId());
        request.setAttribute(OpenApiPrincipal.ATTRIBUTE,
                new OpenApiPrincipal(application.getId(), application.getInstId()));
        request.setAttribute(OpenApiTenant.INST_ID_ATTRIBUTE, application.getInstId());
        quotaService.check(application.getInstId(), OPENAPI_REQUEST_QUOTA, 1);
    }

    private static void reject(HttpServletRequest request, HttpServletResponse response,
                               HttpStatus status, String code, String detail) throws IOException {
        LOGGER.info("Rejected Open API personal access token request {} {}: code={}",
                request.getMethod(), request.getRequestURI(), code);
        RiskProblemWriter.write(response, status, code, detail, null);
    }
}