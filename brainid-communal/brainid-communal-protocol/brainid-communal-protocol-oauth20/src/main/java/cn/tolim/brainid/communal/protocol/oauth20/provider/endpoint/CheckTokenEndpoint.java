package cn.tolim.brainid.communal.protocol.oauth20.provider.endpoint;

import cn.tolim.brainid.communal.authentication.core.condition.ConditionalOnProtocolEndpoints;
import cn.tolim.brainid.communal.protocol.oauth20.common.OAuth2AccessToken;
import cn.tolim.brainid.communal.protocol.oauth20.common.OAuth2Constants;
import cn.tolim.brainid.communal.protocol.oauth20.common.exceptions.InvalidTokenException;
import cn.tolim.brainid.communal.protocol.oauth20.provider.OAuth2Authentication;
import cn.tolim.brainid.communal.protocol.oauth20.provider.authentication.OAuth2ClientAuthenticator;
import cn.tolim.brainid.communal.protocol.oauth20.provider.token.AccessTokenConverter;
import cn.tolim.brainid.communal.protocol.oauth20.provider.token.DefaultAccessTokenConverter;
import cn.tolim.brainid.communal.protocol.oauth20.provider.token.ResourceServerTokenServices;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.apache.commons.logging.Log;
import org.apache.commons.logging.LogFactory;
import org.springframework.security.authentication.InsufficientAuthenticationException;
import org.springframework.stereotype.Controller;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseBody;

import java.util.Map;

@Tag(name = "2-1-OAuth v2.0 API文档模块")
@ConditionalOnProtocolEndpoints
@Controller
@ResponseBody
public class CheckTokenEndpoint {

    protected final Log logger = LogFactory.getLog(getClass());
    private final ResourceServerTokenServices resourceServerTokenServices;
    private final OAuth2ClientAuthenticator clientAuthenticator;
    private AccessTokenConverter accessTokenConverter = new DefaultAccessTokenConverter();

    public CheckTokenEndpoint(ResourceServerTokenServices resourceServerTokenServices,
                              OAuth2ClientAuthenticator clientAuthenticator) {
        this.resourceServerTokenServices = resourceServerTokenServices;
        this.clientAuthenticator = clientAuthenticator;
    }

    public void setAccessTokenConverter(AccessTokenConverter accessTokenConverter) {
        this.accessTokenConverter = accessTokenConverter;
    }

    @Operation(summary = "OAuth 2.0 token检查接口", description = "传递参数token", method = "POST")
    @PostMapping(OAuth2Constants.ENDPOINT.ENDPOINT_CHECK_TOKEN)
    public Map<String, ?> checkToken(@RequestParam(OAuth2Constants.PARAMETER.TOKEN) String value,
                                     HttpServletRequest request, HttpServletResponse response) {
        try {
            clientAuthenticator.authenticate(request);
        } catch (InsufficientAuthenticationException e) {
            response.setStatus(HttpServletResponse.SC_UNAUTHORIZED);
            response.setHeader("WWW-Authenticate", "Basic realm=\"oauth2/client\"");
            return Map.of();
        }

        OAuth2AccessToken token = resourceServerTokenServices.readAccessToken(value);
        if (token == null) {
            throw new InvalidTokenException("Token was not recognised");
        }

        if (token.isExpired()) {
            throw new InvalidTokenException("Token has expired");
        }

        OAuth2Authentication authentication = resourceServerTokenServices.loadAuthentication(token.getValue());

        Map<String, ?> tokenInfo = accessTokenConverter.convertAccessToken(token, authentication);

        return tokenInfo;
    }

}
