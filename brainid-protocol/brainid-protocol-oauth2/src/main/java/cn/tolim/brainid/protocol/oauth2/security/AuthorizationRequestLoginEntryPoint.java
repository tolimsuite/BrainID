package cn.tolim.brainid.protocol.oauth2.security;

import java.io.IOException;
import java.net.URLEncoder;
import java.nio.charset.StandardCharsets;

import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.springframework.security.core.AuthenticationException;
import org.springframework.security.web.AuthenticationEntryPoint;

public final class AuthorizationRequestLoginEntryPoint implements AuthenticationEntryPoint {

    private final String loginPage;

    public AuthorizationRequestLoginEntryPoint(String loginPage) {
        this.loginPage = loginPage;
    }

    @Override
    public void commence(
            HttpServletRequest request,
            HttpServletResponse response,
            AuthenticationException authException) throws IOException {
        String returnTo = request.getRequestURL().toString();
        if (request.getQueryString() != null && !request.getQueryString().isBlank()) {
            returnTo = returnTo + "?" + request.getQueryString();
        }
        String separator = loginPage.contains("?") ? "&" : "?";
        response.sendRedirect(loginPage + separator + "redirect="
                + URLEncoder.encode(returnTo, StandardCharsets.UTF_8));
    }
}