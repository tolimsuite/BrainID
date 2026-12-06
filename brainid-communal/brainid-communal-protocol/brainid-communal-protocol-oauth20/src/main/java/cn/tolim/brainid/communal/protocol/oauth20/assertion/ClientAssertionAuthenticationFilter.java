package cn.tolim.brainid.communal.protocol.oauth20.assertion;

import cn.tolim.brainid.communal.data.apps.entity.ClientDetails;
import cn.tolim.brainid.communal.protocol.oauth20.common.OAuth2Constants;
import cn.tolim.brainid.communal.protocol.oauth20.common.exceptions.OAuth2Exception;
import cn.tolim.brainid.communal.protocol.oauth20.provider.ClientDetailsService;
import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.apache.commons.lang3.StringUtils;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.core.userdetails.User;
import org.springframework.web.filter.OncePerRequestFilter;

import java.io.IOException;
import java.nio.charset.StandardCharsets;

public class ClientAssertionAuthenticationFilter extends OncePerRequestFilter {

    private static final Logger LOGGER =
            LoggerFactory.getLogger(ClientAssertionAuthenticationFilter.class);

    private final ClientDetailsService clientDetailsService;

    private final JwtAssertionService assertionService;

    public ClientAssertionAuthenticationFilter(ClientDetailsService clientDetailsService,
                                               JwtAssertionService assertionService) {
        this.clientDetailsService = clientDetailsService;
        this.assertionService = assertionService;
    }

    @Override
    protected void doFilterInternal(HttpServletRequest request, HttpServletResponse response,
                                    FilterChain filterChain) throws ServletException, IOException {
        String assertion = request.getParameter(OAuth2Constants.PARAMETER.CLIENT_ASSERTION);
        String assertionType = request.getParameter(OAuth2Constants.PARAMETER.CLIENT_ASSERTION_TYPE);
        if (StringUtils.isBlank(assertion) && StringUtils.isBlank(assertionType)) {
            filterChain.doFilter(request, response);
            return;
        }
        if (StringUtils.isBlank(assertion)
                || !OAuth2Constants.PARAMETER.CLIENT_ASSERTION_TYPE_JWT_BEARER.equals(assertionType)) {
            reject(response, HttpServletResponse.SC_BAD_REQUEST, "invalid_request",
                    "The client assertion type is not supported");
            return;
        }
        String clientId = request.getParameter(OAuth2Constants.PARAMETER.CLIENT_ID);
        if (StringUtils.isBlank(clientId)) {
            reject(response, HttpServletResponse.SC_BAD_REQUEST, "invalid_request",
                    "client_id is required with a client assertion");
            return;
        }
        ClientDetails client = loadClient(clientId);
        if (client == null) {
            reject(response, HttpServletResponse.SC_UNAUTHORIZED, "invalid_client",
                    "Client authentication failed");
            return;
        }
        try {
            assertionService.verifyClientAssertion(client, assertion);
        } catch (OAuth2Exception exception) {
            LOGGER.info("Client assertion rejected for client {}: {}", clientId, exception.getMessage());
            reject(response, HttpServletResponse.SC_UNAUTHORIZED, "invalid_client",
                    "Client authentication failed");
            return;
        }
        User principal = new User(clientId, "", client.getAuthorities());
        UsernamePasswordAuthenticationToken authentication =
                new UsernamePasswordAuthenticationToken(principal, null, principal.getAuthorities());
        SecurityContextHolder.getContext().setAuthentication(authentication);
        filterChain.doFilter(request, response);
    }

    private ClientDetails loadClient(String clientId) {
        try {
            return clientDetailsService.loadClientByClientId(clientId, true);
        } catch (RuntimeException exception) {
            LOGGER.info("Client assertion rejected: client {} is not registered", clientId);
            return null;
        }
    }

    private static void reject(HttpServletResponse response, int status, String error,
                               String description) throws IOException {
        response.setStatus(status);
        response.setContentType(MediaType.APPLICATION_JSON_VALUE);
        response.setCharacterEncoding(StandardCharsets.UTF_8.name());
        response.setHeader(HttpHeaders.CACHE_CONTROL, "no-store");
        response.getWriter().write("{\"error\":\"" + error + "\",\"error_description\":\""
                + description + "\"}");
    }
}