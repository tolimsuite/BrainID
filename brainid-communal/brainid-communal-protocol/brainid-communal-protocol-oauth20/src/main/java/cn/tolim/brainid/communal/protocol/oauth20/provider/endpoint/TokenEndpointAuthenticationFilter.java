package cn.tolim.brainid.communal.protocol.oauth20.provider.endpoint;

import cn.tolim.brainid.communal.authentication.core.SignPrincipal;
import cn.tolim.brainid.communal.authentication.core.web.AuthorizationUtils;
import cn.tolim.brainid.communal.core.http.AuthorizationHeader;
import cn.tolim.brainid.communal.core.http.AuthorizationHeaderUtils;
import cn.tolim.brainid.communal.data.common.entity.WebContext;
import cn.tolim.brainid.communal.protocol.oauth20.common.OAuth2Constants;
import cn.tolim.brainid.communal.protocol.oauth20.common.util.OAuth2Utils;
import cn.tolim.brainid.communal.protocol.oauth20.provider.AuthorizationRequest;
import cn.tolim.brainid.communal.protocol.oauth20.provider.OAuth2Authentication;
import cn.tolim.brainid.communal.protocol.oauth20.provider.OAuth2Request;
import cn.tolim.brainid.communal.protocol.oauth20.provider.OAuth2RequestFactory;
import jakarta.servlet.*;
import jakarta.servlet.annotation.WebFilter;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.security.authentication.AuthenticationDetailsSource;
import org.springframework.security.authentication.AuthenticationManager;
import org.springframework.security.authentication.BadCredentialsException;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.AuthenticationException;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.core.userdetails.User;
import org.springframework.security.web.authentication.WebAuthenticationDetailsSource;
import org.springframework.security.web.util.matcher.RequestMatcher;
import org.springframework.web.HttpRequestMethodNotSupportedException;

import java.io.IOException;
import java.util.Arrays;
import java.util.HashMap;
import java.util.Map;
import java.util.Set;

@WebFilter(filterName = "TokenEndpointAuthenticationFilter",
        urlPatterns = {
                OAuth2Constants.ENDPOINT.ENDPOINT_TOKEN + "/" + "*",
                OAuth2Constants.ENDPOINT.ENDPOINT_TENCENT_IOA_TOKEN + "/" + "*"})
public class TokenEndpointAuthenticationFilter implements Filter {

    static final Logger _logger = LoggerFactory.getLogger(TokenEndpointAuthenticationFilter.class);
    boolean allowOnlyPost;
    private AuthenticationDetailsSource<HttpServletRequest, ?> authenticationDetailsSource = new WebAuthenticationDetailsSource();
    private AuthenticationManager authenticationManager;

    private AuthenticationManager oauth20ClientAuthenticationManager;

    private OAuth2RequestFactory oAuth2RequestFactory;

    public TokenEndpointAuthenticationFilter() {

    }

    public TokenEndpointAuthenticationFilter(AuthenticationManager authenticationManager, OAuth2RequestFactory oAuth2RequestFactory) {
        super();
        this.authenticationManager = authenticationManager;
        this.oAuth2RequestFactory = oAuth2RequestFactory;
    }

    public void setAuthenticationDetailsSource(
            AuthenticationDetailsSource<HttpServletRequest, ?> authenticationDetailsSource) {
        this.authenticationDetailsSource = authenticationDetailsSource;
    }

    @Override
    public void doFilter(ServletRequest req, ServletResponse res, FilterChain chain) throws IOException,
            ServletException {
        _logger.debug("Authentication TokenEndpoint ");
        if (authenticationManager == null) {
            authenticationManager = WebContext.getBean("oauth20UserAuthenticationManager", AuthenticationManager.class);
        }
        if (oAuth2RequestFactory == null) {
            oAuth2RequestFactory = WebContext.getBean("oAuth2RequestFactory", OAuth2RequestFactory.class);
        }
        if (oauth20ClientAuthenticationManager == null) {
            oauth20ClientAuthenticationManager = WebContext.getBean("oauth20ClientAuthenticationManager", AuthenticationManager.class);
        }

        final boolean debug = _logger.isDebugEnabled();
        final HttpServletRequest request = (HttpServletRequest) req;
        final HttpServletResponse response = (HttpServletResponse) res;

        try {
            String grantType = request.getParameter(OAuth2Constants.PARAMETER.GRANT_TYPE);
            if (grantType != null && grantType.equals(OAuth2Constants.PARAMETER.GRANT_TYPE_PASSWORD)) {
                usernamepassword(request, response);
            } else {
                Authentication authentication = ClientCredentials(request, response);
                _logger.trace("getPrincipal " + authentication.getPrincipal().getClass());
                SignPrincipal auth = null;
                if (authentication.getPrincipal() instanceof SignPrincipal) {
                    auth = (SignPrincipal) authentication.getPrincipal();
                } else {
                    auth = new SignPrincipal((User) authentication.getPrincipal());
                }
                auth.setAuthenticated(true);
                UsernamePasswordAuthenticationToken simpleUserAuthentication = new UsernamePasswordAuthenticationToken(auth, authentication.getCredentials(), authentication.getAuthorities());
                AuthorizationUtils.setAuthentication(simpleUserAuthentication);
            }

        } catch (AuthenticationException failed) {
            SecurityContextHolder.clearContext();

            if (debug) {
                _logger.debug("Authentication request for failed: " + failed);
            }

            onUnsuccessfulAuthentication(request, response, failed);

            return;
        }

        chain.doFilter(request, response);
    }

    public void usernamepassword(HttpServletRequest request, HttpServletResponse response) throws IOException, ServletException {
        _logger.debug("Authentication TokenEndpoint ");

        try {
            Authentication credentials = extractCredentials(request);

            if (credentials != null) {
                _logger.debug("Authentication credentials found for '" + credentials.getName() + "'");

                Authentication authResult = authenticationManager.authenticate(credentials);

                _logger.debug("Authentication success: " + authResult.getName());
                String clientId = request.getParameter(OAuth2Constants.PARAMETER.CLIENT_ID);
                String clientSecret = request.getParameter(OAuth2Constants.PARAMETER.CLIENT_SECRET);
                UsernamePasswordAuthenticationToken authRequest = new UsernamePasswordAuthenticationToken(clientId,
                        clientSecret);
                Authentication clientAuth = oauth20ClientAuthenticationManager.authenticate(authRequest);
                if (clientAuth == null) {
                    throw new BadCredentialsException(
                            "No client authentication found. Remember to put a filter upstream of the TokenEndpointAuthenticationFilter.");
                }

                Map<String, String> map = getSingleValueMap(request);
                map.put(OAuth2Constants.PARAMETER.CLIENT_ID, clientAuth.getName());
                AuthorizationRequest authorizationRequest = oAuth2RequestFactory.createAuthorizationRequest(map);

                authorizationRequest.setScope(getScope(request));
                if (clientAuth.isAuthenticated()) {
                    authorizationRequest.setApproved(true);
                }

                OAuth2Request storedOAuth2Request = oAuth2RequestFactory.createOAuth2Request(authorizationRequest);

                AuthorizationUtils.setAuthentication(new OAuth2Authentication(storedOAuth2Request, authResult));

                onSuccessfulAuthentication(request, response, authResult);

            }

        } catch (AuthenticationException failed) {
            SecurityContextHolder.clearContext();

            _logger.debug("Authentication request for failed: " + failed);

            onUnsuccessfulAuthentication(request, response, failed);

            return;
        }
    }

    public Authentication ClientCredentials(HttpServletRequest request, HttpServletResponse response)
            throws AuthenticationException, IOException, ServletException {
        if (allowOnlyPost && !"POST".equalsIgnoreCase(request.getMethod())) {
            throw new HttpRequestMethodNotSupportedException(request.getMethod(), Arrays.asList("POST", "G"));
        }

        String clientId = request.getParameter(OAuth2Constants.PARAMETER.CLIENT_ID);
        String clientSecret = request.getParameter(OAuth2Constants.PARAMETER.CLIENT_SECRET);
        if (clientId == null) {
            String authorization_bearer = request.getHeader("authorization");
            AuthorizationHeader ahc = AuthorizationHeaderUtils.resolve(authorization_bearer);
            clientId = ahc.getUsername();
            clientSecret = ahc.getCredential();
        }

        _logger.trace("clientId " + clientId);

        Authentication authentication = SecurityContextHolder.getContext().getAuthentication();
        if (authentication != null && authentication.isAuthenticated()) {
            return authentication;
        }

        if (clientId == null) {
            throw new BadCredentialsException("No client credentials presented");
        }

        if (clientSecret == null) {
            clientSecret = "";
        }

        clientId = clientId.trim();
        UsernamePasswordAuthenticationToken authRequest = new UsernamePasswordAuthenticationToken(clientId, clientSecret);

        return this.oauth20ClientAuthenticationManager.authenticate(authRequest);
    }

    private Map<String, String> getSingleValueMap(HttpServletRequest request) {
        Map<String, String> map = new HashMap<String, String>();
        Map<String, String[]> parameters = request.getParameterMap();
        for (String key : parameters.keySet()) {
            String[] values = parameters.get(key);
            map.put(key, values != null && values.length > 0 ? values[0] : null);
        }
        return map;
    }

    protected void onSuccessfulAuthentication(HttpServletRequest request, HttpServletResponse response,
                                              Authentication authResult) throws IOException {
    }

    protected void onUnsuccessfulAuthentication(HttpServletRequest request, HttpServletResponse response,
                                                AuthenticationException failed) throws IOException {
    }

    protected Authentication extractCredentials(HttpServletRequest request) {
        String grantType = request.getParameter(OAuth2Constants.PARAMETER.GRANT_TYPE);
        if (grantType != null && grantType.equals(OAuth2Constants.PARAMETER.GRANT_TYPE_PASSWORD)) {
            UsernamePasswordAuthenticationToken result = new UsernamePasswordAuthenticationToken(
                    request.getParameter("username"), request.getParameter("password"));
            result.setDetails(authenticationDetailsSource.buildDetails(request));
            return result;
        }
        return null;
    }

    private Set<String> getScope(HttpServletRequest request) {
        return OAuth2Utils.parseParameterList(request.getParameter(OAuth2Constants.PARAMETER.SCOPE));
    }

    @Override
    public void init(FilterConfig filterConfig) throws ServletException {
    }

    @Override
    public void destroy() {
    }

    protected static class ClientCredentialsRequestMatcher implements RequestMatcher {

        private String path;

        public ClientCredentialsRequestMatcher(String path) {
            this.path = path;

        }

        @Override
        public boolean matches(HttpServletRequest request) {
            String uri = request.getRequestURI();
            int pathParamIndex = uri.indexOf(';');

            if (pathParamIndex > 0) {
                uri = uri.substring(0, pathParamIndex);
            }

            String clientId = request.getParameter(OAuth2Constants.PARAMETER.CLIENT_ID);

            if (clientId == null) {
                return false;
            }

            if ("".equals(request.getContextPath())) {
                return uri.endsWith(path);
            }

            return uri.endsWith(request.getContextPath() + path);
        }

    }

}
