package cn.tolim.brainid.sso.web;

import java.io.IOException;

import cn.tolim.brainid.communal.context.request.RequestContext;
import cn.tolim.brainid.communal.context.scope.RequestContexts;
import cn.tolim.brainid.communal.logger.fields.LogFields;
import cn.tolim.brainid.communal.web.error.ApiError;
import cn.tolim.brainid.core.session.error.SessionErrorCodes;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.security.core.AuthenticationException;
import org.springframework.security.web.AuthenticationEntryPoint;
import tools.jackson.databind.json.JsonMapper;

public final class SsoAuthenticationEntryPoint implements AuthenticationEntryPoint {

    private static final Logger log = LoggerFactory.getLogger(SsoAuthenticationEntryPoint.class);

    private final JsonMapper jsonMapper;

    public SsoAuthenticationEntryPoint(JsonMapper jsonMapper) {
        this.jsonMapper = jsonMapper;
    }

    @Override
    public void commence(
            HttpServletRequest request, HttpServletResponse response, AuthenticationException authException)
            throws IOException {
        ApiError error = ApiError.of(
                HttpStatus.UNAUTHORIZED, SessionErrorCodes.LOGIN_REQUIRED, "login required", traceId());
        byte[] body = jsonMapper.writeValueAsBytes(error);
        response.setStatus(HttpStatus.UNAUTHORIZED.value());
        response.setContentType(MediaType.APPLICATION_PROBLEM_JSON_VALUE);
        response.setContentLength(body.length);
        response.getOutputStream().write(body);
        log.info("request rejected {}", LogFields.of()
                .with("method", request.getMethod())
                .with("path", request.getRequestURI())
                .with("code", SessionErrorCodes.LOGIN_REQUIRED)
                .with("outcome", "unauthenticated")
                .text());
    }

    private static String traceId() {
        return RequestContexts.current().map(RequestContext::traceId).orElse(null);
    }
}