package cn.tolim.brainid.openapi.security;

import cn.tolim.brainid.communal.core.constant.auth.ConstsStatus;
import cn.tolim.brainid.communal.crypto.password.PasswordReciprocal;
import cn.tolim.brainid.communal.identity.scim.OpenApiTenant;
import cn.tolim.brainid.communal.data.apps.entity.Apps;
import cn.tolim.brainid.communal.data.apps.service.AppsService;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Component;
import org.springframework.web.servlet.HandlerInterceptor;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.util.Base64;

@Component
public class RestApiAuthenticationInterceptor implements HandlerInterceptor {

    private static final Logger LOGGER =
            LoggerFactory.getLogger(RestApiAuthenticationInterceptor.class);
    private static final String BASIC_PREFIX = "Basic ";
    private static final int CREDENTIAL_SEPARATOR = ':';

    private final AppsService appsService;
    private final PasswordReciprocal passwordReciprocal;

    public RestApiAuthenticationInterceptor(AppsService appsService,
                                            PasswordReciprocal passwordReciprocal) {
        this.appsService = appsService;
        this.passwordReciprocal = passwordReciprocal;
    }

    @Override
    public boolean preHandle(HttpServletRequest request,
                             HttpServletResponse response,
                             Object handler) throws Exception {
        String header = request.getHeader("Authorization");
        ApplicationCredential credential = parse(header);
        Apps application = credential == null ? null : authenticate(credential);
        if (application == null) {
            LOGGER.info("Rejected Open API request {} {}: invalid application credential",
                    request.getMethod(), request.getRequestURI());
            response.sendError(HttpServletResponse.SC_UNAUTHORIZED,
                    "Invalid application credential");
            return false;
        }
        request.setAttribute(ApplicationCredential.ATTRIBUTE, application.getId());
        request.setAttribute(OpenApiPrincipal.ATTRIBUTE,
                new OpenApiPrincipal(application.getId(), application.getInstId()));
        request.setAttribute(OpenApiTenant.INST_ID_ATTRIBUTE, application.getInstId());
        return true;
    }

    private Apps authenticate(ApplicationCredential credential) {
        Apps application = appsService.get(credential.appId());
        if (application == null || application.getStatus() != ConstsStatus.ACTIVE) {
            return null;
        }
        String storedSecret;
        try {
            storedSecret = passwordReciprocal.decoder(application.getSecret());
        } catch (RuntimeException exception) {
            LOGGER.error("Application secret could not be decoded: appId={}",
                    credential.appId(), exception);
            return null;
        }
        if (storedSecret == null
                || !MessageDigest.isEqual(
                        storedSecret.getBytes(StandardCharsets.UTF_8),
                        credential.secret().getBytes(StandardCharsets.UTF_8))) {
            return null;
        }
        return application;
    }

    private static ApplicationCredential parse(String header) {
        if (header == null || !header.startsWith(BASIC_PREFIX)) {
            return null;
        }
        String encoded = header.substring(BASIC_PREFIX.length()).trim();
        byte[] decoded;
        try {
            decoded = Base64.getDecoder().decode(encoded);
        } catch (IllegalArgumentException exception) {
            return null;
        }
        String value = new String(decoded, StandardCharsets.UTF_8);
        int separator = value.indexOf(CREDENTIAL_SEPARATOR);
        if (separator <= 0 || separator == value.length() - 1) {
            return null;
        }
        return new ApplicationCredential(
                value.substring(0, separator),
                value.substring(separator + 1));
    }

    record ApplicationCredential(String appId, String secret) {

        static final String ATTRIBUTE =
                "cn.tolim.brainid.openapi.application";
    }
}