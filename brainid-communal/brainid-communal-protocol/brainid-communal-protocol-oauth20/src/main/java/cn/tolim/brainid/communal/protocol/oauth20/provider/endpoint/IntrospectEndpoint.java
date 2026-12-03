package cn.tolim.brainid.communal.protocol.oauth20.provider.endpoint;

import cn.tolim.brainid.communal.authentication.core.SignPrincipal;
import cn.tolim.brainid.communal.authentication.core.condition.ConditionalOnProtocolEndpoints;
import cn.tolim.brainid.communal.core.http.HttpResponseAdapter;
import cn.tolim.brainid.communal.core.http.RequestTokenUtils;
import cn.tolim.brainid.communal.core.util.codec.JsonUtils;
import cn.tolim.brainid.communal.protocol.oauth20.common.OAuth2Constants;
import cn.tolim.brainid.communal.protocol.oauth20.common.exceptions.OAuth2Exception;
import cn.tolim.brainid.communal.protocol.oauth20.provider.OAuth2Authentication;
import cn.tolim.brainid.communal.protocol.oauth20.provider.authentication.OAuth2ClientAuthenticator;
import cn.tolim.brainid.communal.protocol.oauth20.provider.token.DefaultTokenServices;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.apache.commons.lang3.StringUtils;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.security.authentication.InsufficientAuthenticationException;
import org.springframework.stereotype.Controller;
import org.springframework.web.bind.annotation.PostMapping;

@Tag(name = "2-1-OAuth v2.0 API文档模块")
@ConditionalOnProtocolEndpoints
@Controller
public class IntrospectEndpoint {
    static final Logger _logger = LoggerFactory.getLogger(IntrospectEndpoint.class);
    private final HttpResponseAdapter httpResponseAdapter;
    private final DefaultTokenServices oauth20tokenServices;
    private final OAuth2ClientAuthenticator clientAuthenticator;

    public IntrospectEndpoint(HttpResponseAdapter httpResponseAdapter, DefaultTokenServices oauth20tokenServices,
                              OAuth2ClientAuthenticator clientAuthenticator) {
        this.httpResponseAdapter = httpResponseAdapter;
        this.oauth20tokenServices = oauth20tokenServices;
        this.clientAuthenticator = clientAuthenticator;
    }

    @Operation(summary = "OAuth 2.0 令牌验证接口", description = "请求参数access_token , header Authorization , token ", method = "POST")
    @PostMapping(OAuth2Constants.ENDPOINT.ENDPOINT_BASE + "/introspect")
    public void introspect(HttpServletRequest request, HttpServletResponse response) {
        try {
            clientAuthenticator.authenticate(request);
        } catch (InsufficientAuthenticationException e) {
            response.setStatus(HttpServletResponse.SC_UNAUTHORIZED);
            response.setHeader("WWW-Authenticate", "Basic realm=\"oauth2/client\"");
            return;
        }

        String accessToken = RequestTokenUtils.resolveAccessToken(request);

        OAuth2Authentication oAuth2Authentication = null;
        Introspection introspection = new Introspection();
        try {
            oAuth2Authentication = oauth20tokenServices.loadAuthentication(accessToken);
            if (oAuth2Authentication != null) {
                String sub = "";
                if (oAuth2Authentication.getUserAuthentication() != null) {
                    sub = ((SignPrincipal) oAuth2Authentication.getUserAuthentication().getPrincipal()).getUsername();
                } else {
                    sub = oAuth2Authentication.getOAuth2Request().getClientId();
                }
                if (StringUtils.isNotBlank(sub)) {
                    introspection.setSub(sub, true);
                }
            }
        } catch (OAuth2Exception e) {
            _logger.error("OAuth2Exception ", e);
        }

        httpResponseAdapter.write(response, JsonUtils.toString(introspection), "json");
    }

    public class Introspection {

        boolean active;
        String sub;

        public boolean isActive() {
            return active;
        }

        public void setActive(boolean active) {
            this.active = active;
        }

        public String getSub() {
            return sub;
        }

        public void setSub(String sub, boolean active) {
            this.sub = sub;
            this.active = active;
        }

    }

}
