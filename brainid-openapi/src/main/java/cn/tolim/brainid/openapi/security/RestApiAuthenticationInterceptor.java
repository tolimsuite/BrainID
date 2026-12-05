package cn.tolim.brainid.openapi.security;

import cn.tolim.brainid.communal.data.apps.entity.Apps;
import cn.tolim.brainid.communal.data.risk.QuotaService;
import cn.tolim.brainid.communal.identity.scim.OpenApiTenant;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Component;
import org.springframework.web.servlet.HandlerInterceptor;

import java.util.Optional;

@Component
public class RestApiAuthenticationInterceptor implements HandlerInterceptor {

    private static final Logger LOGGER =
            LoggerFactory.getLogger(RestApiAuthenticationInterceptor.class);
    private static final String AUTHORIZATION_HEADER = "Authorization";
    private static final String APPLICATION_ID_ATTRIBUTE =
            "cn.tolim.brainid.openapi.application";
    private static final String OPENAPI_REQUEST_QUOTA = "openapi.requests";

    private final ApplicationCredentialAuthenticator authenticator;
    private final QuotaService quotaService;

    public RestApiAuthenticationInterceptor(ApplicationCredentialAuthenticator authenticator,
                                            QuotaService quotaService) {
        this.authenticator = authenticator;
        this.quotaService = quotaService;
    }

    @Override
    public boolean preHandle(HttpServletRequest request,
                             HttpServletResponse response,
                             Object handler) throws Exception {
        Optional<Apps> authenticated =
                authenticator.authenticate(request.getHeader(AUTHORIZATION_HEADER));
        if (authenticated.isEmpty()) {
            LOGGER.info("Rejected Open API request {} {}: invalid application credential",
                    request.getMethod(), request.getRequestURI());
            response.sendError(HttpServletResponse.SC_UNAUTHORIZED,
                    "Invalid application credential");
            return false;
        }
        Apps application = authenticated.get();
        request.setAttribute(APPLICATION_ID_ATTRIBUTE, application.getId());
        request.setAttribute(OpenApiPrincipal.ATTRIBUTE,
                new OpenApiPrincipal(application.getId(), application.getInstId()));
        request.setAttribute(OpenApiTenant.INST_ID_ATTRIBUTE, application.getInstId());
        quotaService.check(application.getInstId(), OPENAPI_REQUEST_QUOTA, 1);
        return true;
    }
}